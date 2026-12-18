"""Runs statemachine.asl.json in threads, so local runs and tests exercise the
real workflow file. Covers only the parts of ASL that file uses, and raises on
anything else."""
import json
import re
import threading
import time
import uuid


class _Stopped(BaseException):
    pass


class Client:
    """Stands in for boto3.client("stepfunctions")."""

    class exceptions:
        class TaskTimedOut(Exception): pass
        class TaskDoesNotExist(Exception): pass
        class InvalidToken(Exception): pass
        class ExecutionAlreadyExists(Exception): pass

    def __init__(self, definition, functions, speed=1.0):
        self.states, self.first = definition["States"], definition["StartAt"]
        self.functions, self.speed = functions, speed
        self.tokens, self.runs = {}, {}
        self.lock = threading.Lock()
        self.stopping = threading.Event()

    def start_execution(self, stateMachineArn, name, input):
        with self.lock:
            if name in self.runs:
                raise self.exceptions.ExecutionAlreadyExists()
            run = self.runs[name] = {"trail": [], "status": "RUNNING"}
        run["thread"] = threading.Thread(target=self._run, args=(run, json.loads(input)), daemon=True)
        run["thread"].start()

    def send_task_success(self, taskToken, output):
        with self.lock:
            slot = self.tokens.get(taskToken)
            if slot is None:
                raise self.exceptions.TaskDoesNotExist()
            if slot["event"].is_set():
                raise self.exceptions.TaskTimedOut()
            slot["output"] = json.loads(output)
            slot["event"].set()

    def _run(self, run, state):
        name = self.first
        try:
            while name:
                run["trail"].append(name)
                name, state = self._step(self.states[name], state)
            run["status"] = "SUCCEEDED"
        except _Stopped:
            run["status"] = "ABORTED"
        except Exception as e:
            run["status"], run["error"] = "FAILED", repr(e)
            raise

    def stop(self):
        """End every execution and wait for its thread."""
        self.stopping.set()
        for slot in list(self.tokens.values()):
            slot["event"].set()
        for run in list(self.runs.values()):
            run["thread"].join(5)

    def _step(self, st, data):
        if self.stopping.is_set():
            raise _Stopped()
        kind = st["Type"]
        if kind == "Succeed":
            return None, data
        if kind == "Choice":
            for c in st["Choices"]:
                if _matches(c, data):
                    return c["Next"], data
            return st["Default"], data
        if kind == "Wait":
            seconds = float(st.get("Seconds") or _path(data, st["SecondsPath"]))
            self.stopping.wait(seconds * self.speed)
            return st["Next"], data
        assert kind == "Task", f"unsupported state type {kind}"
        tries = 1 + sum(r["MaxAttempts"] for r in st.get("Retry", []))
        for attempt in range(tries):
            try:
                out = self._task(st, data)
                path = st.get("ResultPath", "$")
                return st["Next"], out if path == "$" else {**data, path[2:]: out}
            except Exception as e:
                if attempt + 1 < tries:
                    time.sleep(0.05)
                    continue
                for c in st.get("Catch", []):
                    err = {"Error": type(e).__name__, "Cause": str(e)}
                    return c["Next"], {**data, c["ResultPath"][2:]: err}
                raise

    def _task(self, st, data):
        token = uuid.uuid4().hex
        params = _fill(st["Parameters"], data, token)
        if not st["Resource"].endswith(".waitForTaskToken"):
            return _wire(self.functions[st["Resource"]](params))
        slot = self.tokens[token] = {"event": threading.Event(), "output": None}
        self.functions[params["FunctionName"]](params["Payload"])
        seconds = st.get("TimeoutSeconds") or _path(data, st["TimeoutSecondsPath"])
        if not slot["event"].wait(float(seconds) * self.speed):
            with self.lock:
                if not slot["event"].is_set():
                    slot["event"].set()
                    raise TimeoutError("States.Timeout")
        if self.stopping.is_set():
            raise _Stopped()
        return slot["output"]


def _wire(v):
    """Step Functions only carries JSON. Anything else must fail here too."""
    return json.loads(json.dumps(v))


def _path(data, path):
    for key in path.split(".")[1:]:
        data = data[key]
    return data


def _matches(c, data):
    if "And" in c:
        return all(_matches(x, data) for x in c["And"])
    try:
        value = _path(data, c["Variable"])
    except KeyError:
        if "IsPresent" in c:
            return not c["IsPresent"]
        raise
    if "IsPresent" in c:
        return c["IsPresent"]
    op = next(k for k in c if k not in ("Variable", "Next"))
    assert op in ("StringEquals", "BooleanEquals"), f"unsupported comparison {op}"
    return value == c[op]


def _fill(node, data, token):
    if not isinstance(node, dict):
        return node
    out = {}
    for k, v in node.items():
        if k.endswith(".$"):
            out[k[:-2]] = token if v == "$$.Task.Token" else data if v == "$" else _path(data, v)
        else:
            out[k] = _fill(v, data, token)
    return out


def load(path, **arns):
    return json.loads(re.sub(r"\$\{(\w+)\}", lambda m: arns[m.group(1)], open(path).read()))
