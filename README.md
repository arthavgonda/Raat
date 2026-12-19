# Raat

A cold-wave night dispatcher. Someone reports a person sleeping out in the cold, by voice, in Hindi or
English. An agent judges how urgent it is, asks the nearest volunteer with a blanket, moves on if they
don't answer, and tells the reporter when help arrives.

There is an Android app (`app/`) and a web app (`web/`). Both use the same server (`backend/`), so a report
from one reaches volunteers on the other.

## Run the demo for free, without AWS

    cd backend
    uv venv --python 3.13 .venv && uv pip install --python .venv/bin/python -r requirements-dev.txt
    .venv/bin/python -m local.server

It prints the addresses, the invite code, and a demo NGO's coordinator and join links. The web app is at `http://localhost:8787`. Each tab opened with a
different `?phone=` number (`/?phone=2`, `/?phone=3`) acts as a separate phone, so one computer can play the whole demo.

For the Android app, put the address in `local.properties`, then run it from Android Studio on two or three
phones or emulators:

    raat.apiUrl=http://<this computer's Wi-Fi address>:8787     # emulators need no setting

Locally, every recording "says" the same sample sentence and rules stand in for the AI. Typed reports are
used as written. `RAAT_HEARS="Mm, they are on my location, um, total one..."` changes the sample sentence.

## Deploy to AWS

1. As an account admin, attach `backend/iam-deployer-policy.json` to the user your CLI is signed in as.
   It lets that user create roles named `raat-*`, so treat the user as privileged and remove the policy
   when you no longer deploy.
2. `cd backend && ./deploy.sh you@example.com` deploys to us-east-1, prints the web app's address and the
   invite code, and points the Android app at AWS.
3. Add each NGO with `.venv/bin/python ngo.py add "Its name"`. It prints a coordinator link that works once.
   The coordinator opens it on their phone, shares the join link with their volunteers, approves them, and
   adds their shelters and free beds. There are no demo shelters on AWS.

`./destroy.sh` removes everything. `.venv/bin/python -m local.live_check` plays the whole demo against the
deployed server for about a cent and deletes what it made.

**The AI model.** `deploy.sh` uses the cheapest model the account may call: Amazon Nova Micro, then Nova Lite,
then Claude Haiku 5.5, then Haiku 4.5. If none answers, rules do the judging. `MODELS="..." ./deploy.sh` picks
others. Run `deploy.sh` again after the account gains access to a model.

Everything runs in **us-east-1** (N. Virginia), the default in `deploy.sh`, `destroy.sh` and `seed.py`.
Recordings, transcripts and locations are therefore stored in the United States. The AI call goes through
Bedrock's global profile, so AWS may process it in another region.

## NGOs and volunteers

Volunteers see where vulnerable people sleep, so nobody gets in on their own:

- `ngo.py add` makes an NGO and a one-time coordinator link. `ngo.py link <id>` makes a new one; `ngo.py list` shows them all.
- The coordinator gets a dashboard in the web app (below). Its Volunteers section has the join link and its
  8-letter code, who is waiting and who is in; its Shelters section has beds free.
- Someone opens the join link (or types the code in the Android app), gives a name and phone number, and waits.
  The coordinator phones them, then approves or removes them. Removing takes effect at once: off duty, and any
  job they hold goes to the next volunteer.
- "Stop this link and make a new one" retires a join code that has gone too far.
- The invite code `deploy.sh` prints still lets you in directly. Keep it to yourself.
- A new NGO's dashboard shows three first steps (add a shelter, share the join link, approve someone) until
  all three are done.

### The first screen and the volunteer introduction

The first time Raat opens (in the app, or in a browser that has not used it) it says what Raat is and offers
two ways in: "Someone needs help now", the bigger button, straight to reporting, and "Volunteer with Raat". The
language switch is in the top bar. Reporters pay one tap, once. People who used Raat before, or open a join or
coordinator link, skip it. Android asks for location after this choice, not over it.

Volunteering the first time opens four steps, in the app and on the web. Every step has a back arrow and the
same four-part bar at the top; back on the first step leaves for reporting.

1. Name, phone and code. This is where they join, so a wrong code is caught straight away. Coming back here
   after joining keeps what was typed, and joining again updates it.
2. How they get around: on foot, cycle, scooter or motorbike, or car. Saved on the server, where it sets how far
   away they are asked (2, 5, 15 and 15 km) and the arrival time they are given.
3. Location and notifications, each with its reason. One button asks for each in turn, rows already allowed show
   a tick, and "Not now" moves on.
4. How a request works: up to three asked at once, the first yes goes, saying no is fine, call 112 first if
   someone isn't breathing.

**After an update.** Volunteers who joined on an older version don't go through it again. Each time the app
opens it checks what is missing, and a pop-up over the duty screen asks only that. Steps 2 to 4 count; a refused
permission or "how it works" is asked once per version, and how they travel is asked until it is answered.
When you add a question, add it to `needs()` in `ui/Onboarding.kt` and `web/js/core.js`, and raise
`ONBOARDING_VERSION` in `Repo.kt` and `core.js`. To see the whole introduction again on a phone, clear the app's data.

The pictures are Lottie animations drawn in code (`design/lottie/make.py`). The web loads the player and each
picture only on the first screen and volunteer screens, so reporting itself never waits for them. With animations turned off on the phone or
in the browser, each shows one still frame.

## Who sees what

There are no tabs. Each person gets one home screen and a switch in the header, the way Airbnb, Turo and
Fiverr switch between their two kinds of user:

- **Someone passing by** opens on Report someone. The switch says Volunteer.
- **A volunteer** switches between their duty screen and Report someone. The duty screen tells them their NGO
  can see where they are while on duty.
- **A coordinator** also has Dashboard; with three choices the switch opens a short menu.

**The dashboard** (web only) is for coordinators, on a laptop or a phone. It is scoped to the NGO's area: within
15 km of its shelters and of where its volunteers last went on duty. It shows:

- tonight's reports (or the last 7 days) on a chart of the area, with what was said, as a list with the ones
  nobody went to first, and as counts that hide or show each kind on the chart;
- volunteers on duty and where they are, with a strand to the person they are going to;
- for one report: its story, the nearest of the NGO's volunteers with their phone numbers, directions, and
  **Ask volunteers again** when nobody went (more may be on duty later in the night). The reporter's page
  keeps checking such a report for three hours, so they see it change.

It never shows who made a report. The chart is drawn by the page, with no street map: a street map from Amazon
Location is billed per image and can be added under the same dots.

Reporters and volunteers have no dashboard: they are outside, on a phone, at night, and get one task per screen.
Whoever runs Raat has no view of every report either; one login that can see every sleeping person and every
volunteer's number is the riskiest thing to leak. A view of totals and areas without names would be the safe
version of that, if it is wanted.

## How it works

    Phone -> API Gateway -> api.py -> DynamoDB
                              |
                              v
        Step Functions:  transcribe -> agent -> ask the nearest 3 -> wait -> ask 3 more -> arrival
                         (Transcribe)  (Strands + Haiku 5.5)      (pauses cost nothing)

| Hard part | What happens | Where |
|---|---|---|
| Two reports, one person | The agent compares descriptions of open reports nearby. A per-area counter makes the final write fail if another report landed meanwhile, and it looks again. If unsure, it sends a second volunteer. | `store.open_incident` |
| Asking volunteers | Like a ride app: the nearest 3 are asked at once and the first to tap goes. One saying no leaves the others asked; if all say no or nobody answers in time, the next 3 are asked. The rest are told someone is going. | `worker.pick`, `api.decline` |
| Two volunteers, one job | One transaction that only succeeds while nobody holds the job. Late taps are allowed; the first one wins. | `store.claim` |
| Stale shelter beds | Old counts rank lower. A bed is held on accept. "It's full" corrects the count for everyone and finds another shelter. | `store.shelters_near`, `hold_bed` |
| Rambling speech | "Mm, they are on my location, um, total one. Yes, they are awake, uh, but they are shivering." shows the volunteer **1 person · Awake · Shivering**, with the ums dropped from the words. The AI does it when it is on, rules in Hindi, Hinglish and English when it is not. What wasn't said shows as "How many? Not said" so the volunteer checks. A second report of the same person adds what the first left out. | `rules.details`, `agent.Plan` |
| Emergencies | Rules in Hindi, Hinglish and English catch red flags. The AI can add an emergency but never cancel one. 112 is one tap from every reporting screen. | `rules.py`, `agent.enforce` |
| AI down, or budget spent | Rules take over and the volunteer plays the recording. Help is still sent. | `worker.triage_rules` |

## Design: the blanket

One knitted blanket hangs behind every screen and shows what is happening. It is real cloth: drag it.

| Moment | The blanket |
|---|---|
| Speaking a report | your voice knits it, one row for about every second, so each report has its own pattern |
| Waiting for a volunteer | grows with each step |
| A volunteer's countdown | unravels onto the ball of yarn; when it is gone, time is up |
| Help arrives | is finished and fringed |
| Off duty, on duty | undyed wool, then dyed |
| Medical emergency | is gone; the screen is red, and nothing else in the app is red except 112 |

It is drawn in code (`ui/Cloth.kt`, `ui/Knit.kt`, `ui/Blanket.kt`) because it follows a voice, a clock and a
finger. It stops moving after 40 quiet seconds to save battery, and when the phone has animations turned off.
`RAAT_FILM=1 ./gradlew :app:testDebugUnitTest --tests '*film*'` films the demo to `app/build/film`.

## The web app

Plain JavaScript with no framework. `bundle_web.py` packs the script, styles and Latin fonts into one 107 KB page, and
a small function with no access to any data serves it from the API's own address.

Browsers stop a page that is closed or asleep, so a volunteer has to keep it open to be asked. It holds the
screen on while on duty. For real volunteers the Android app is the better choice.

## Cost (us-east-1 list prices, December 2026)

| | |
|---|---|
| One voice report | about $0.005 with Haiku 5.5: 20 s of Transcribe $0.002, travel times $0.0015, Haiku about $0.001, workflow $0.0006. Haiku 4.5 adds about $0.01, and a web report adds $0.0005 to name the place |
| 500 reports and 10 volunteers on duty 12 h every night | about $5 a month |
| Nobody using it | about $0 |
| Flooded with traffic for a whole month | about $25 |

Four limits hold that last line: 3.2 requests a second at the API (about 20 volunteers on duty), 0.3 web page loads
a second after a first crowd of 200, 200 reports a day, and $6 a month of AI (`AiBudgetUsd`), after which rules take over. AWS budget emails are only a backstop, since they arrive hours
late; they count the whole account, not just Raat. Haiku token use is an estimate until it runs on Bedrock.

Choices that keep it cheap: no servers or always-on parts, arm64, the phone's own geocoder and maps app,
recordings capped at 30 s and deleted after a day, one travel-time lookup for at most three volunteers.

## Tests

    cd backend && .venv/bin/python -m pytest       # includes concurrent races on the real workflow file
    ./gradlew :app:testDebugUnitTest               # draws every screen to app/build/screens

With `RAAT_SPEED=0.1 .venv/bin/python -m local.server` running, the Android tests also play the whole demo
through the app's real client code.

## Before real use

- Polling keeps volunteers reachable without Firebase, at some cost in battery. Push is the next step.
- Each NGO's coordinator vets its own volunteers, by phone. Make sure every NGO you add knows that is their job.
- Have a native speaker review the Hindi, and a clinician the red flags and first-aid lines.

Font: Anek, SIL Open Font License (`app/src/main/assets/licenses`).
