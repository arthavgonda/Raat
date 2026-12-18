"""The cost fuse: a running monthly total in micro-dollars.

AWS Budgets only emails hours after the money is gone. This counter is checked
before each paid AI call and updated after it. A few calls already in flight
can overshoot, which is worth cents.
"""
import time

from . import config, store

# Micro-dollars. us-east-1 list prices (Mumbai's are the same for these), AWS price files, December 2026.
TOKENS = {"nova-micro": (0.035, 0.14), "nova-lite": (0.06, 0.24),  # in, out
          "haiku-5-5": (0.10, 0.50), "haiku-4-5": (1.0, 5.0)}  # Claude: global profile
TRANSCRIBE_SECOND = 100
ROUTE = 500
PLACE = 500


def tokens(usage):
    """What one model run cost. An unknown model is priced as the dearest one here."""
    each = next((v for k, v in TOKENS.items() if k in config.MODEL_ID), max(TOKENS.values()))
    return usage["inputTokens"] * each[0] + usage["outputTokens"] * each[1]


def _key():
    return {"pk": "SPEND#" + time.strftime("%Y-%m", time.gmtime()), "sk": "META"}


def total_usd():
    item = store.table().get_item(Key=_key()).get("Item") or {}
    return float(item.get("micro", 0)) / 1e6


def allowed():
    return total_usd() < config.AI_BUDGET_USD


def add(kind, micro):
    micro = int(round(micro))
    if micro > 0:
        store.table().update_item(
            Key=_key(), UpdateExpression="ADD micro :m, #k :m",
            ExpressionAttributeNames={"#k": kind}, ExpressionAttributeValues={":m": micro})
