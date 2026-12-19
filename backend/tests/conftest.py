import pathlib
import sys
import time

import pytest

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path[:0] = [str(ROOT), str(ROOT / "src")]

from stack import INVITE, Stack  # noqa: E402

HERE = (28.6139, 77.2090)


class World(Stack):
    n = 0

    def phone(self):
        return self.call("POST", "/devices")[1]["token"]

    def volunteer(self, name, north_m=500, blankets=3):
        t = self.phone()
        assert self.call("POST", "/volunteers",
                         {"name": name, "inviteCode": INVITE, "blankets": blankets}, t)[0] == 200
        assert self.call("POST", "/duty", {"onDuty": True, "lat": HERE[0] + north_m / 111320,
                                           "lng": HERE[1], "blankets": blankets}, t)[0] == 200
        return t

    def report(self, text="A man is sleeping on the footpath", token=None, at=HERE, rid=None, **kw):
        token = token or self.phone()
        World.n += 1
        rid = rid or f"report-{World.n:06d}"
        s, b = self.call("POST", "/reports",
                         {"id": rid, "text": text, "lat": at[0], "lng": at[1], **kw}, token)
        assert s == 200, b
        return token, rid

    def view(self, token, rid):
        return self.call("GET", f"/reports/{rid}", None, token)[1]

    def duty(self, token):
        return self.call("GET", "/duty", None, token)[1]

    def wait(self, fn, what="condition", seconds=10):
        end = time.time() + seconds
        while time.time() < end:
            v = fn()
            if v:
                return v
            time.sleep(0.02)
        raise AssertionError(f"timed out waiting for {what}")

    def offered(self, token):
        return self.wait(lambda: self.duty(token)["offer"], "an offer")


@pytest.fixture
def make():
    made = []

    def build(**kw):
        made.append(World(**kw))
        return made[-1]
    yield build
    for w in made:
        w.close()


@pytest.fixture
def w(make):
    return make()


@pytest.fixture
def fast(make):
    """Offers last a fraction of a second, so nobody has to wait for timeouts."""
    return make(speed=0.01)
