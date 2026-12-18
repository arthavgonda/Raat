"""Deterministic triage.

Two jobs: a safety floor under the model (the model may raise an emergency,
never cancel one found here), and a full fallback when the model is down or the
monthly AI budget is spent.
"""
import re

_EN = (r"\b(?:unconscious|unresponsive|passed out|collapsed|"
       r"(?:not|isn'?t|is not|stopped|no longer|barely) (?:respond\w*|breath\w*|mov\w*|wak\w*)|"
       r"(?:won'?t|can'?t|cannot|doesn'?t|does not|will not) (?:wake|respond|move|breathe)\w*|"
       r"no pulse|bleeding|seizure|overdose|heart attack|"
       r"(?:lips?|face|skin) (?:is |are |has |have |turned |turning |gone )*blue|blue lips|"
       r"hit by (?:a |an )?(?:car|bus|truck|bike|vehicle)|dying|dead)\b")
_HINGLISH = (r"\b(?:behosh|hosh (?:me |mein |main )?nah?i+n?|sa+ns (?:\w+ )?nah?i+n?|"
             r"hil (?:bhi )?nah?i+n?|uth (?:bhi )?nah?i+n?|jawab nah?i+n?|"
             r"khoo?n (?:beh|bah|nikal|aa)\w*|mar (?:gaya|gayi|raha|rahi)|daura)\b")
_HI = (r"(?:बेहोश|होश (?:में |मे )?(?:नहीं|नही)|(?:साँस|सांस|सास) (?:\S+ )?(?:नहीं|नही)|"
       r"हिल (?:भी )?(?:नहीं|नही)|उठ (?:भी )?(?:नहीं|नही)|जवाब (?:नहीं|नही)|"
       r"(?:खून|ख़ून) (?:बह|निकल|आ)|मर (?:गया|गई|रहा|रही)|दौरा पड़|(?:होंठ|होठ) नील)")
_RED = re.compile(f"{_EN}|{_HINGLISH}|{_HI}", re.I)
_NEGATED = re.compile(r"\b(?:not|isn'?t|no) (?:unconscious|unresponsive|bleeding|dead|dying)\b|"
                      r"बेहोश (?:नहीं|नही)|\bbehosh nah?i+n?", re.I)
_HIGH = re.compile(r"\b(?:child|children|baby|infant|kid|pregnant|old (?:man|woman|lady)|elderly|"
                   r"shiver\w*|wet|fever|sick|barefoot|no blanket|bach+[aei]\w*|bud+h?[aie]\w*|"
                   r"kaa?mp|thithur\w*|bukhar|bima+r)\b|"
                   r"बच्च|बूढ़|बुजुर्ग|बुज़ुर्ग|गर्भवती|काँप|कांप|ठिठुर|बुखार|बीमार|भीग|नंगे पैर", re.I)


def red_flag(text):
    """The phrase that makes this an emergency, or None."""
    m = _RED.search(_NEGATED.sub(" ", text or ""))
    return m.group(0).strip() if m else None


def urgency(text):
    # Silence is not reassurance: an unreadable report is treated as high.
    if not (text or "").strip() or _HIGH.search(text):
        return "high"
    return "normal"


# ------------------------------------------------------------- details ---
# What a volunteer wants to know before setting out, pulled from rambling
# speech in English, Hinglish or Hindi. Codes, not words: each app says them in
# its own language. Order here is the order they are shown.
TAGS = ("awake", "asleep", "baby", "child", "elderly", "pregnant",
        "shivering", "wet", "sick", "injured", "no_blanket", "barefoot", "hungry")
_TAG = {
    "awake": r"\bawake\b|\bwoke up\b|\b(?:is|are) up\b|\bsitting\b|\btalking\b|\bconscious\b|\beyes (?:are )?open\b|"
             r"\bjaa?g(?:e|a|i|te|ta|ti)?\b|\bjaa?g rah\w*|\bbaith(?:e|a|i)\b|"
             r"जाग|जगे|जगा|जगी|बैठे|बैठा|बैठी|बात कर",
    "asleep": r"\basleep\b|\bsleeping\b|\bso (?:rah\w*|gay\w*)|\bso(?:y|i)[aei]?\b|"
              r"सो रह|सो गए|सो गया|सो गई|सोए|सोये|सोया|सोई|नींद में",
    "baby": r"\bbab(?:y|ies)\b|\binfants?\b|\bnewborn\b|\btoddlers?\b|\bshishu\b|शिशु|नवजात|दुधमुँह|दुधमुंह",
    "child": r"\bchild(?:ren)?\b|\bkids?\b|\b(?:little|small|young) (?:boy|girl)s?\b|\bba(?:c?ch+|chch)(?:a|e|i|on)\b|"
             r"बच्च|बच्ची|बालक|बालिका",
    "elderly": r"\bold (?:man|men|woman|women|lady|ladies|person|people|couple|uncle|aunty)\b|\belderly\b|"
               r"\baged\b|\bsenior citizens?\b|\bgrand(?:father|mother|pa|ma)\b|"
               r"\bbud+h?[aei]\b|\bbuzurg\b|\bbujurg\b|\bdaa?d[ai]\b|\bnaa?n[ai]\b|"
               r"बूढ़|बुढ़|बूढ|बुजुर्ग|बुज़ुर्ग|वृद्ध|दादी|दादा|नानी|नाना",
    "pregnant": r"\bpregnant\b|\bgarbh ?vati\b|\bpet se\b|गर्भवती|पेट से",
    "shivering": r"\bshiver\w*|\btrembl\w*|\bshaking\b|\bfreezing\b|\bkaa?[nm]p\w*|\bthithur\w*|काँप|कांप|कंप|ठिठुर",
    "wet": r"\bwet\b|\bsoaked\b|\bdrenched\b|\bgeel[aei]\b|\bbh[ie]+g\w*|गीले|गीला|गीली|भीग|भिग",
    "sick": r"\bsick\b|\bill\b|\bfever\w*|\bcough\w*|\bvomit\w*|\bunwell\b|\bbee?maa?r\b|\bbukhaa?r\b|"
            r"\bkhaa?nsi\b|बीमार|बुखार|बुख़ार|खांसी|खाँसी|उल्टी",
    "injured": r"\binjur\w*|\bhurt\b|\bwound\w*|\blimp\w*|\bchot\b|\bghayal\b|\bzakhm\w*|चोट|घायल|ज़ख़्म|जख्म|ज़ख्म",
    "no_blanket": r"\bno (?:blankets?|covering|cover|warm clothes|jacket|sweater|quilt)\b|"
                  r"\bwithout (?:a |any )?(?:blankets?|jacket|sweater|warm clothes)\b|\bnothing to cover\b|"
                  r"\b(?:don'?t|doesn'?t|do not|does not|did not|didn'?t) have (?:a |any )?(?:blankets?|warm clothes|jacket)\b|"
                  r"\bkambal (?:bhi )?nah?i|\bbina kambal\b|(?:कम्बल|कंबल) (?:भी )?(?:नहीं|नही)|बिना (?:कम्बल|कंबल)|"
                  r"ओढ़ने (?:को|के लिए) (?:कुछ )?(?:नहीं|नही)",
    "barefoot": r"\bbarefoot\w*|\bno (?:shoes|slippers|chappals?)\b|\bnange (?:pair|paon|paa?nv)\b|\bbina chappal\b|"
                r"नंगे (?:पैर|पांव|पाँव)|बिना चप्पल",
    "hungry": r"\bhungry\b|\bstarving\b|\b(?:not|hasn'?t|haven'?t) eaten\b|\bno food\b|\bbh[ou]+kh\w*|"
              r"\bkhaa?na nah?i|भूख|भूखे|भूखा|भूखी|खाना (?:नहीं|नही)",
}
_TAG_RE = {k: re.compile(v, re.I) for k, v in _TAG.items()}
# "not wet", "isn't even shivering" / "काँप नहीं रहे", "kaanp bhi nahi"
_NOT_BEFORE = re.compile(r"(?:\bnot|n'?t|\bno|\bnever|\bnor)\s+(?:\w+\s+)?$", re.I)
_NOT_AFTER = re.compile(r"^\S*\s*(?:\S+\s+)?(?:नहीं|नही|nahi+n?|nai)(?:\b|\s|$)", re.I)
_SELF_NEGATING = {"no_blanket", "barefoot", "hungry"}

_NUM = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8,
        "nine": 9, "ten": 10, "a couple of": 2, "couple of": 2,
        "ek": 1, "do": 2, "teen": 3, "char": 4, "chaar": 4, "paanch": 5, "panch": 5, "chhe": 6,
        "che": 6, "saat": 7, "aath": 8, "nau": 9, "das": 10,
        "एक": 1, "दो": 2, "तीन": 3, "चार": 4, "पांच": 5, "पाँच": 5, "छह": 6, "छः": 6, "सात": 7,
        "आठ": 8, "नौ": 9, "दस": 10}
_N = r"(\d{1,2}|" + "|".join(sorted((re.escape(k) for k in _NUM), key=len, reverse=True)) + r")"
_WHO = (r"(?:people|persons?|men|man|women|woman|ladies|lady|kids?|child(?:ren)?|boys?|girls?|guys?|"
        r"adults?|babies|baby|of them|family members|log|logon|aadmi|admi|bande|banda|ba(?:c?ch+|chch)[aei]|aurat\w*|jan[ae]?|"
        r"लोग|लोगों|आदमी|व्यक्ति|बच्चे|बच्चा|बच्ची|बच्चियां|औरत\S*|महिला\S*|बुजुर्ग|जन|शख़्स|शख्स)")
_COUNT = re.compile(rf"(?:^|[\s,.])(?:in )?(?:total|kul|कुल)\s*(?:of\s+)?{_N}(?=$|[\s,.])|"
                    rf"(?:^|[\s,.]){_N}\s+(?:\S+\s+)?{_WHO}(?=$|[\s,.!?।])", re.I)
_ONE = re.compile(r"\b(?:alone|by (?:him|her)self|someone|somebody)\b|\bakel[ae]\b|अकेल", re.I)
# Each "a woman", "an old man", "her 8 year old son" is one more person.
_EACH = re.compile(r"\b(?:an?|his|her|their)\s+(?:[\w-]+\s+){0,3}?"
                   r"(?:man|woman|lady|person|guy|boy|girl|child|kid|baby|infant|son|daughter|grandson|"
                   r"granddaughter|wife|husband|mother|father)\b", re.I)
_AGE = re.compile(r"(\d{1,3})\s*(?:-\s*)?(?:years?|yrs?|saal|साल|वर्ष|बरस)", re.I)
_FILLER = re.compile(r"(?:(?<=^)|(?<=[\s,.]))(?:u+m+|u+h+m*|h+m+|m+|e+r+m+|a+h+|अं+|उम+|हम्म+)[,.]?(?=\s|$)", re.I)


def _said(tag, text):
    """True if any mention of this tag is not negated."""
    for m in _TAG_RE[tag].finditer(text):
        if tag in _SELF_NEGATING:
            return m.start() + 1
        before, after = text[max(0, m.start() - 24):m.start()], text[m.end():m.end() + 16]
        if not (_NOT_BEFORE.search(before) or _NOT_AFTER.search(after)):
            return m.start() + 1  # where, so awake/asleep can keep the later one
    return 0


def details(text):
    """{"people": count or None if not said, "tags": [codes]} from a report's words."""
    text = " ".join((text or "").split())
    where = {t: _said(t, text) for t in TAGS}
    if re.search(r"\bnot (?:awake|up)\b|जाग (?:नहीं|नही) रह|\bjaag nahi", text, re.I) and not where["awake"]:
        where["asleep"] = where["asleep"] or 1
    if where["awake"] and where["asleep"]:  # "was sleeping, now awake": the later one stands
        where["asleep" if where["awake"] > where["asleep"] else "awake"] = 0
    if red_flag(text):  # "won't wake" is an emergency, not asleep
        where["awake"] = where["asleep"] = 0
    for m in _AGE.finditer(text):
        age = int(m.group(1))
        if age < 2:
            where["baby"] = where["baby"] or 1
        elif age < 15:
            where["child"] = where["child"] or 1
        elif age >= 60:
            where["elderly"] = where["elderly"] or 1
    if where["baby"]:
        where["child"] = where["child"] if re.search(r"\bchild(?:ren)?\b|\bkids\b|बच्चे", text, re.I) else 0
    return {"people": people(text), "tags": [t for t in TAGS if where[t]]}


def people(text):
    found = []
    for m in _COUNT.finditer(text):
        raw = (m.group(1) or m.group(2)).lower()
        n = int(raw) if raw.isdigit() else _NUM.get(raw)
        if n:
            found.append((bool(m.group(1)), n, m.group(0)))
    total = [n for is_total, n, _ in found if is_total]
    if total:
        return min(50, total[-1])
    if found:
        generic = [n for _, n, s in found if re.search(r"people|persons|of them|log\b|logon|लोग|जन", s, re.I)]
        return min(50, max(generic) if generic else sum(n for _, n, _ in found))
    each = len(_EACH.findall(text))
    return each or (1 if _ONE.search(text) else None)


def tidy(text):
    """Drops the ums and uhs, keeps every real word."""
    out = _FILLER.sub("", " ".join((text or "").split()))
    out = re.sub(r"\s+([,.?!।])", r"\1", out)
    out = re.sub(r"([,.?!।])(?:\s*,)+", r"\1", out)
    out = re.sub(r"^[\s,.]+", "", " ".join(out.split()))
    return re.sub(r"(^|[.?!]\s+)([a-z])", lambda m: m.group(1) + m.group(2).upper(), out)
