import pytest

from raat import geo, rules


@pytest.mark.parametrize("text", [
    "he is not responding", "She is unconscious", "the man isn't breathing properly",
    "he won't wake up", "his lips are blue", "he was hit by a car", "there is a lot of bleeding",
    "aadmi behosh hai", "saans nahi le raha", "uth nahi raha hai", "khoon beh raha hai",
    "आदमी बेहोश है", "साँस नहीं ले रहा", "वो हिल नहीं रहा", "होश में नहीं है",
    "खून बह रहा है", "होंठ नीले पड़ गए हैं"])
def test_red_flags(text):
    assert rules.red_flag(text)


@pytest.mark.parametrize("text", [
    "", "a man is sleeping on the footpath", "he has a blue blanket", "he is breathing fine",
    "he is not bleeding", "not unconscious, just asleep", "नीली चादर में सो रहे हैं",
    "बेहोश नहीं है, सो रहा है", "ek aadmi so raha hai", "सड़क किनारे सो रहे हैं, ठंड लग रही है"])
def test_not_emergencies(text):
    assert rules.red_flag(text) is None


def test_urgency():
    assert rules.urgency("an old man shivering") == "high"
    assert rules.urgency("बच्चे के साथ एक औरत") == "high"
    assert rules.urgency("") == "high"
    assert rules.urgency("a man asleep near the gate") == "normal"


def test_points_within_radius_always_share_a_cell():
    import random
    rnd = random.Random(7)
    for _ in range(3000):
        lat, lng = rnd.uniform(8, 35), rnd.uniform(69, 96)
        lat2, lng2 = lat + rnd.uniform(-.0013, .0013), lng + rnd.uniform(-.0013, .0013)
        if geo.haversine_m(lat, lng, lat2, lng2) <= 150:
            a = geo.cells_covering(lat, lng, 150, 6)
            b = geo.cells_covering(lat2, lng2, 150, 6)
            assert geo.geohash(lat, lng, 6) in b and geo.geohash(lat2, lng2, 6) in a
            assert len(a) <= 4


@pytest.mark.parametrize("text, people, tags", [
    ("Mm, they are on my location, um, total one. yes, they are awake, uh, but they are shivering.",
     1, ["awake", "shivering"]),
    ("सड़क किनारे एक बुजुर्ग आदमी सो रहे हैं। उनके पास कम्बल नहीं है।", 1, ["asleep", "elderly", "no_blanket"]),
    ("do log hain, ek bachcha bhi hai, kaanp rahe hain, kambal nahi hai", 2,
     ["child", "shivering", "no_blanket"]),
    ("an old man by the bus stop, he's not shivering but he has no blanket, barefoot", 1,
     ["elderly", "no_blanket", "barefoot"]),
    ("a woman with a baby sleeping outside the temple, she's wet", 2, ["asleep", "baby", "wet"]),
    ("he was sleeping, now he's awake and talking", None, ["awake"]),
    ("Two adults and one child under the flyover", 3, ["child"]),
    ("two people, one is a child", 2, ["child"]),
    ("वो काँप नहीं रहे, लेकिन बीमार लग रहे हैं, तीन लोग हैं", 3, ["sick"]),
    ("a 70 year old lady and her 8 yr old grandson", 2, ["child", "elderly"]),
    ("someone is lying there, not awake", 1, ["asleep"]),
    ("उन्हें चोट नहीं लगी है, बस भूखे हैं", None, ["hungry"]),
    ("uh he won't wake up, I think he's not breathing", None, []),  # an emergency, not "asleep"
    ("there are some people, I don't know how many", None, []),
])
def test_details_from_rambling_speech(text, people, tags):
    assert rules.details(text) == {"people": people, "tags": tags}


def test_tidy_drops_fillers_only():
    assert rules.tidy("Mm, they are on my location, um, total one. yes, they are awake, uh, but "
                      "they are shivering.") == ("They are on my location, total one. Yes, they are "
                                                 "awake, but they are shivering.")
    assert rules.tidy("umbrella man, hmm. near the mall") == "Umbrella man, near the mall"
    assert rules.tidy("") == ""
