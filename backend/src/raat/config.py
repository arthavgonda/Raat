"""Everything tunable lives here, read once from the environment."""
import os

TABLE = os.environ.get("TABLE", "raat")
BUCKET = os.environ.get("BUCKET", "raat-audio")
STATE_MACHINE_ARN = os.environ.get("STATE_MACHINE_ARN", "")
MODEL_ID = os.environ.get("MODEL_ID", "global.anthropic.claude-haiku-5-5")
INVITE_SHA256 = os.environ.get("INVITE_SHA256", "")
NGO_SIGNUPS_PER_DAY = 30  # NGOs that may sign themselves up in a day, across the service
# Email codes for volunteers and NGOs (people.py): the Cognito pools that send them, in English and in Hindi. Empty: off.
EMAIL_POOL = os.environ.get("EMAIL_POOL", "")
EMAIL_POOL_HI = os.environ.get("EMAIL_POOL_HI", "")
CODES_PER_DAY = 45  # across the service; without SES, Cognito sends 50 a day for the whole account
CODES_EACH_PER_DAY = 5  # for one phone, and to one address
CODE_TRIES_PER_DAY = 15
CODE_VALID_S = 3600
CODE_AGAIN_S = 60  # before "Send it again" sends another
CODE_STANDS_S = 3000  # asked for in any other way within this long, the code already sent still stands
EMERGENCY_NUMBER = os.environ.get("EMERGENCY_NUMBER", "112")
USE_LOCATION = os.environ.get("USE_LOCATION", "1") == "1"

# --- cost controls -------------------------------------------------------
# Ceiling per calendar month for pay-per-use AI (Bedrock + Transcribe +
# Location). When it is reached the app keeps working on rules alone.
AI_BUDGET_USD = float(os.environ.get("AI_BUDGET_USD", "6"))
# Each workflow costs about $0.001, so this bounds them at about $6 a month.
REPORTS_PER_DAY = int(os.environ.get("REPORTS_PER_DAY", "200"))
MAX_AUDIO_BYTES = 400_000
MAX_TEXT_CHARS = 600
REPORTS_PER_DEVICE_PER_DAY = int(os.environ.get("REPORTS_PER_DEVICE_PER_DAY", "10"))
POLL_IDLE_S = int(os.environ.get("POLL_IDLE_S", "10"))
POLL_ACTIVE_S = int(os.environ.get("POLL_ACTIVE_S", "4"))

# --- dispatch policy -----------------------------------------------------
OFFER_SECONDS = {"critical": 30, "high": 45, "normal": 60}
WAVE_SIZE = 3  # asked at once; the first to tap goes, like a ride app
SEARCH_RADIUS_KM = [3, 5, 8, 8]  # widens each time nobody is found; the last is one more try
# How a volunteer gets around: speed in town at night (km/h), and the furthest they are asked to go (km).
# About half an hour for each.
TRAVEL = {"foot": (4.5, 2), "cycle": (12, 5), "bike": (20, 8), "car": (22, 8)}
MAX_ETA_MIN = 40  # by road: someone just across a river can be an hour away
NGO_AREA_KM = 15  # how far from its shelters and volunteers an NGO's dashboard shows reports
DEFAULT_TRAVEL = "bike"  # for volunteers who joined before Raat asked


def travel(mode):
    """(km/h, furthest km) for a way of travelling, or for a two-wheeler if it is not known."""
    return TRAVEL.get(mode or "", TRAVEL[DEFAULT_TRAVEL])
ROUND_WAIT_S = 60
DUTY_STALE_S = 360  # a phone silent this long is treated as off duty
DEDUPE_HOURS = 3
DEDUPE_MAX_M = 150
SHELTER_STALE_H = 3
DATA_TTL_DAYS = 30
