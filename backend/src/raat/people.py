"""Who someone is, beyond the phone they hold: an email address, confirmed once with a 6-digit code.

  EMAIL#hash / META        the phone that volunteers with this address, the NGO it runs, and whether an
                           NGO has taken them out; never the address itself
  CODE#phone#hash / META   the code last sent from this phone to this address, hashed, for an hour

Only people who volunteer or run an NGO are asked, since they learn where people sleep. Reporting
someone never needs it. Raat makes the code and checks it. Amazon Cognito only sends it, as its invitation
mail: the "username" is the person's first name and the "temporary password" is the code, as those are the
two things its free mail can carry. It is told to forget the address as soon as it is confirmed; Raat keeps
a hash, to recognise it again, and a masked copy to show its owner.

Off unless the stack was deployed with EmailCodes=on (see deploy.sh).
"""
import hashlib
import hmac
import logging
import re
import secrets
import unicodedata
from datetime import datetime, timedelta, timezone

import boto3
from botocore.exceptions import ClientError

from . import config, orgs, store

log = logging.getLogger()
ADDRESS = re.compile(r"[!-?A-~]{1,64}@[a-z0-9-]+(\.[a-z0-9-]+)+")


class Refused(Exception):
    def __init__(self, status, code):
        super().__init__(code)
        self.status, self.code = status, code


def on():
    return bool(config.EMAIL_POOL)


def address(raw):
    """The address as it is written to, or None."""
    email = str(raw or "").strip().lower()
    return email if len(email) <= 254 and ADDRESS.fullmatch(email) else None


def fingerprint(email):
    """The same for every spelling of one inbox: no +tag, and Gmail ignores dots."""
    name, _, host = email.partition("@")
    name = name.partition("+")[0] or name
    if host in ("gmail.com", "googlemail.com"):
        name, host = name.replace(".", ""), "gmail.com"
    return hashlib.sha256(f"{name}@{host}".encode()).hexdigest()


def masked(email):
    name, _, host = email.partition("@")
    return f"{name[0]}•••{name[-1] if len(name) > 2 else ''}@{host}"


# --------------------------------------------------------------- codes ---

def first_name(raw, hindi=False):
    """What the mail greets them by. It goes to whatever address was typed, so letters only: no links, no numbers."""
    for word in unicodedata.normalize("NFC", str(raw or "")).split():
        if 2 <= len(word) <= 20 and word[0].isalpha() and all(unicodedata.category(c)[0] in "LM" or c in "'-" for c in word):
            return word
    return "दोस्त" if hindi else "there"


def _hash(salt, code):
    return hashlib.sha256(f"{salt}:{code}".encode()).hexdigest()


def _tidy(cognito):
    """Addresses typed in and never confirmed are not kept for longer than a day."""
    old = datetime.now(timezone.utc) - timedelta(days=1)
    for pool in {config.EMAIL_POOL, config.EMAIL_POOL_HI} - {""}:
        for user in cognito.list_users(UserPoolId=pool, Limit=60)["Users"]:
            if user["UserCreateDate"] < old:
                cognito.admin_delete_user(UserPoolId=pool, Username=user["Username"])


def codes_left():
    """Whether Amazon will still send a code today. Its own count starts again at 09:00 UTC."""
    return store.used_today("CODES", resets_at=9) < config.CODES_PER_DAY


def send_code(dev_id, email, name="", lang="en", again=False):
    """Mails a code, unless the one this phone was sent for this address still stands: only [again] replaces that,
    and not within a minute. Returns the seconds until another may be asked for."""
    key, now, hindi = f"{dev_id}#{fingerprint(email)}", store.now(), lang == "hi"
    last = store.get("CODE", key)
    if last and now - int(last["sentAt"]) < (config.CODE_AGAIN_S if again else config.CODE_STANDS_S):
        return max(0, int(last["sentAt"]) + config.CODE_AGAIN_S - now)
    if not store.bump_daily(f"CODES#{dev_id}", config.CODES_EACH_PER_DAY) or \
            not store.bump_daily(f"CODES#{fingerprint(email)}", config.CODES_EACH_PER_DAY):
        raise Refused(429, "too_many_codes")
    code, salt = f"{secrets.randbelow(10 ** 6):06d}", secrets.token_hex(8)
    name, pool = first_name(name, hindi), hindi and config.EMAIL_POOL_HI or config.EMAIL_POOL
    fresh = {"pk": f"CODE#{key}", "sk": "META", "salt": salt, "hash": _hash(salt, code), "sentAt": now, "name": name,
             "pool": pool, "ttl": store.ttl(1)}
    # Two taps at once: one mail.
    if not store.put_over(fresh, last, "sentAt"):
        return config.CODE_AGAIN_S
    try:
        _mail(email, name, code, pool)
    except Refused:
        store.put_back(fresh, last)  # nothing was sent, so what stood before stands
        raise
    return config.CODE_AGAIN_S


def _mail(email, name, code, pool):
    if not store.bump_daily("CODES", config.CODES_PER_DAY, resets_at=9):
        raise Refused(429, "no_codes_today")
    cognito = boto3.client("cognito-idp")
    try:
        _tidy(cognito)
    except ClientError:
        log.exception("could not tidy the pools")
    send = lambda: cognito.admin_create_user(
        UserPoolId=pool, Username=name, TemporaryPassword=code, DesiredDeliveryMediums=["EMAIL"],
        UserAttributes=[{"Name": "email", "Value": email}, {"Name": "email_verified", "Value": "true"}])
    try:
        try:
            send()
        except ClientError as e:
            if e.response["Error"]["Code"] != "UsernameExistsException":
                raise
            # Someone of the same name, whose mail has gone out: Cognito has nothing more to do for them.
            cognito.admin_delete_user(UserPoolId=pool, Username=name)
            send()
    except ClientError as e:
        why = e.response["Error"]
        log.warning("no code sent: %s %s", why["Code"], why.get("Message", ""))
        if "daily" in why.get("Message", "").lower():
            store.use_up("CODES", config.CODES_PER_DAY, resets_at=9)
            raise Refused(429, "no_codes_today")
        if why["Code"] in ("LimitExceededException", "TooManyRequestsException"):
            raise Refused(429, "too_many_codes")
        raise Refused(400, "bad_email")


def check_code(dev_id, email, code):
    code = re.sub(r"\s", "", str(code or ""))
    if not re.fullmatch(r"[0-9]{6}", code):
        raise Refused(400, "bad_code")
    if not store.bump_daily(f"TRIES#{dev_id}", config.CODE_TRIES_PER_DAY) or \
            not store.bump_daily(f"TRIES#{fingerprint(email)}", config.CODE_TRIES_PER_DAY):
        raise Refused(429, "too_many_tries")
    sent = store.get("CODE", f"{dev_id}#{fingerprint(email)}")
    if not sent or store.now() - int(sent["sentAt"]) > config.CODE_VALID_S:
        raise Refused(400, "old_code")
    if not hmac.compare_digest(sent["hash"], _hash(sent["salt"], code)):
        raise Refused(400, "bad_code")
    store.table().delete_item(Key={"pk": sent["pk"], "sk": "META"})  # it works once
    try:
        boto3.client("cognito-idp").admin_delete_user(UserPoolId=sent["pool"], Username=sent["name"])
    except ClientError as e:
        # Already gone when someone of the same name asked after them. _tidy takes whatever is left, within a day.
        if e.response["Error"]["Code"] != "UserNotFoundException":
            log.exception("could not forget a confirmed address")


# ------------------------------------------------------- one person ---

def confirmed(me, email, runs_ngo):
    """The address is theirs. On a new phone they get back what they had: their place with an NGO, which
    leaves the old phone, or the dashboard of the NGO they run. Returns this phone as it is now."""
    mark, before = fingerprint(email), me.get("emailHash")
    if before and before != mark:
        store.update("EMAIL", before, "REMOVE vol", {":d": me["id"]}, cond="vol = :d")
    store.update("DEV", me["id"], "SET emailHash = :h, emailShown = :s REMOVE moved",
                 {":h": mark, ":s": masked(email)})
    rec = store.upsert("EMAIL", mark, "SET confirmedAt = :n", {":n": store.now()})
    me = {**me, "emailHash": mark}
    if me.get("coordOf"):
        store.update("EMAIL", mark, "SET org = :o", {":o": me["coordOf"]})
    elif runs_ngo and rec.get("org"):
        orgs.coordinates(me["id"], rec["org"])
    if me.get("orgId") or me.get("role") == "volunteer" or (rec.get("vol") and not runs_ngo):
        volunteers_here(me)
    return {**store.get("DEV", me["id"]), "id": me["id"]}


def volunteers_here(me):
    """One address volunteers from one phone: the latest."""
    if not me.get("emailHash"):
        return
    rec = store.get("EMAIL", me["emailHash"]) or {}
    store.update("EMAIL", me["emailHash"], "SET vol = :d", {":d": me["id"]})
    if rec.get("vol") not in (None, me["id"]):
        orgs.move(rec["vol"], me)


def forget(me):
    """Everything Raat knows about this person, gone: name, number, email, place with an NGO, where they were.
    The phone can still follow its own reports. If an NGO took them out, that alone is kept for a year,
    against the address's hash, so that deleting everything is not a way back in."""
    orgs.leave(me)
    orgs.step_down(me)
    mark, removed = me.get("emailHash"), me.get("removedAt")
    if mark:
        removed = removed or (store.get("EMAIL", mark) or {}).get("removedAt")
        store.table().delete_item(Key={"pk": f"EMAIL#{mark}", "sk": "META"})
        if removed:
            store.put_new({"pk": f"EMAIL#{mark}", "sk": "META", "removedAt": removed, "ttl": store.ttl(365)})
    store.table().put_item(Item={"pk": f"DEV#{me['id']}", "sk": "META", "secretHash": me["secretHash"], "role": "reporter",
                                 "createdAt": me["createdAt"], **({"removedAt": removed} if removed else {})})
