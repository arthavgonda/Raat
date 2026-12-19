# Raat

Raat (रात, "night") helps people who sleep outside during a cold wave. If you walk past someone shivering on
a footpath at 11 pm, you open Raat and say what you see, in Hindi or English. Raat works out how urgent it is
and asks volunteers nearby who are carrying blankets. One of them goes, and you can watch them on the way.

| | |
|---|---|
| **Try it live** | [u1mjskk7fc.execute-api.us-east-1.amazonaws.com](https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/) (web app, on AWS) |
| **Android app** | [`app/`](app/) (Kotlin, Jetpack Compose) |
| **Backend** | [`backend/`](backend/) (Python on AWS Lambda, one SAM template) |

**Contents:** [Try it](#try-it) · [How a night goes](#how-a-night-goes) · [Who uses it](#who-uses-it) ·
[How an NGO brings in volunteers](#how-an-ngo-brings-in-volunteers) · [Built on AWS](#built-on-aws) ·
[More](#more)

## The problem

In a North Indian cold wave, someone sleeping outside without a blanket can get hypothermia in one night.
People walking past often want to help, but at that hour they don't know who to call. NGOs have blankets,
volunteers and shelter beds, but they don't hear about the person until morning, if at all.

Raat connects the two in the minute after someone notices.

## Try it

| You are | Open | What happens |
|---|---|---|
| Someone passing by | [u1mjskk7fc.execute-api.us-east-1.amazonaws.com](https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/) | Tap and speak, or type what you see. Raat judges how urgent it is and starts finding a volunteer. You watch on a map. |
| An NGO | [Register an NGO](https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/?ngo=new) | Your dashboard opens at once, with a join link for your volunteers. |
| A volunteer | Your NGO's join link, or the profile button and then "Volunteer with Raat" | Give a name and phone number, go on duty, and get asked when someone near you needs a blanket. |

The Android app does all three, and opens an NGO's join link by itself when it is installed.

## How a night goes

```mermaid
sequenceDiagram
    autonumber
    actor P as Passer-by
    participant R as Raat on AWS
    actor V as Volunteers nearby
    actor N as NGO dashboard
    P->>R: Speaks or types what they see, with the location
    R->>R: Transcribe, then Nova Micro judges urgency
    alt Not waking up or not breathing
        R-->>P: Call 112 first
    end
    R->>V: Asks the 3 nearest at once, for 30 to 60 seconds
    V->>R: The first to tap "I'll go" gets it
    R-->>V: The others' requests disappear, silently
    R-->>P: "Imran is coming, 7 min"
    V->>R: Arrived, and how many blankets were given
    R-->>P: Helped
    R-->>N: On the map all night, with "Ask again" if nobody went
```

## Who uses it

<details>
<summary><b>Someone passing by</b></summary>

No account and no sign-up. They speak or type what they see, and their location goes
with it. If it sounds like a medical emergency (not waking up, not breathing, blue lips), Raat tells them to call
112 first. Otherwise they follow the report on a map: finding a volunteer, someone on the way with an arrival time,
helped. They are told only where things stand, never how many volunteers were asked or said no. The map shows
where help is coming, never where the volunteer is.
After sending, they can leave their number so the volunteer can call if they can't find the person.
Once a volunteer says yes, the two can also write to each other in an anonymous chat and send photos of the spot,
with no number shown on either side. It looks like any messaging app: who it is with along the top, the thread,
and a box at the bottom. Up to four photos wait above the box, each with a cross to take it out, until Send.

</details>
<details>
<summary><b>A volunteer</b></summary>

They go on duty with the number of blankets they carry. When someone near them needs help,
the phone rings with a request that lasts 30 to 60 seconds, shorter when it is more urgent. Up to three volunteers
are asked at once, as a ride app does, and the first to tap goes. The others are not told someone else went: the
request just disappears from their phone, silently. Only someone who taps "I'll go" too late hears it was taken.
Swiping a request left ignores it, like "Can't go". Before saying yes they see only roughly where,
a circle a few streets wide; after, the exact spot, the streets to it, a shelter with a bed held for them, the
reporter's recording, the chat with whoever reported, a Google Maps button with directions for how they travel,
and Call and WhatsApp buttons if the reporter left a number. The spot is always where the report was sent from,
never the reporter's live location. They close the job with what happened: blanket given, taken to a
shelter, refused help, or not found, and how many blankets they gave, since they often find more people there.
If they run short, "Short of blankets?" asks volunteers nearby who carry blankets to bring however many are
needed. It goes out like any request, first to say yes goes, and shows on NGO dashboards around. The
volunteer who asked sees who is bringing them and when.

</details>
<details>
<summary><b>An NGO coordinator</b></summary>

A web dashboard for their area: tonight's reports, volunteers on duty and shelters on a real map (tap a report
to open it), free beds, and a button to ask volunteers again when nobody went. To add a shelter they search its
address or a landmark near it (Amazon Location suggests places), or tap the map, then drag the pin onto the door;
the address under the pin is shown so they can check it. "Use where I am now" works too, when they are there.

</details>
<details>
<summary><b>Anyone can volunteer</b></summary>

The first thing asked is "Are you part of an NGO?". With an NGO, they enter its code.
Without one, no code is needed: they give a name and a phone number and can go on duty at once, in
Raat's own group, and the Raat team can take anyone out from its dashboard. Before saying yes they see only a
rough area; the exact spot comes after. An NGO's code is only for joining that NGO, whose coordinator approves
its own people.

</details>
<details>
<summary><b>An NGO registers itself</b></summary>

An NGO registers itself on the website or in the app ("Run an NGO? Register it", in the profile) and gets its
dashboard and join code at once. In the app the sign-up and the dashboard open on a page inside it, in the app's
look and language; they are the web app's own pages, so there is one dashboard to keep. Until the Raat team has phoned and checked it, two things wait: its shelters
are not offered to volunteers, since a made-up shelter could lure people, and its dashboard does not show
reports, which say where people sleep. The Raat team sees new NGOs on its dashboard and checks each with one tap.

</details>

## How an NGO brings in volunteers

The dashboard has a join link and a code, and one **Share the join link** button, which works as YouTube's
Share does. In the Android app it opens Android's share sheet; in a phone's browser, the phone's own, with every
app on the phone; on a computer, a box with WhatsApp, Telegram, Messages, Email, Facebook and X, and the link with
a Copy button. The message says which NGO is asking, what volunteering means, and the code, so someone with the
app can also type it in. The "Getting started" checklist's share step opens the same thing.

```mermaid
flowchart TD
    A["NGO dashboard: Share the join link<br/>to any app, or copy it"] --> B{"Does the volunteer<br/>have the Raat app?"}
    B -- Yes --> C["The link opens the app on<br/>Volunteer with your NGO, code filled in"]
    B -- No --> D["The link opens the website on<br/>the same page, code filled in"]
    C --> E["They give their name, phone number and blankets, and join"]
    D --> E
    E --> F["They appear on the dashboard under Waiting for you"]
    F --> G["The coordinator calls to check it's them, and taps Approve"]
    G --> H["They go on duty, and Raat asks them when someone near them needs a blanket"]
```

The Android app opens these links because the site serves `/.well-known/assetlinks.json` with the app's signing
certificate. A coordinator's own link opens their dashboard inside the app the same way.

## Built on AWS

Everything runs serverless in us-east-1 and is defined in one AWS SAM template, [`backend/template.yaml`](backend/template.yaml).

```mermaid
flowchart LR
    APP["Android app"] --> GW["API Gateway<br/>HTTP API"]
    WEB["Web app and NGO dashboard"] --> GW
    GW --> SITE["Lambda: site<br/>serves the web app"]
    GW --> API["Lambda: api"]
    API --> DB[("DynamoDB<br/>reports, volunteers, NGOs, shelters")]
    API --> S3[("S3<br/>recordings and photos, 1 day")]
    API --> SF["Step Functions<br/>one run per report"]
    API --> LOC
    SF --> TR["Transcribe<br/>Hindi or English"]
    SF --> AG["Lambda: agent<br/>Strands Agents + Bedrock Nova Micro"]
    SF --> WK["Lambda: worker<br/>ask 3 nearest, wait, ask 3 more"]
    AG --> LOC["Amazon Location Service<br/>travel times and routes"]
    WK --> LOC
    AG --> DB
    WK --> DB
```

<details>
<summary><b>What each AWS service does</b></summary>

| AWS service | What it does in Raat |
|---|---|
| **AWS Lambda** | Four functions, Python 3.13 on arm64. `ApiFunction` handles every call from the app and the web app. `WorkerFunction` runs the steps of the dispatch workflow: transcribing, picking volunteers, sending and expiring requests. `AgentFunction` is the dispatcher agent. `SiteFunction` serves the web app. |
| **Amazon API Gateway** | One HTTP API for the Android app, the web app and the NGO dashboard. |
| **AWS Step Functions** | One workflow run per report: transcribe, judge, ask volunteers, wait, ask more, wait for arrival. The waits use task tokens, so the workflow pauses until a volunteer taps yes or arrives. |
| **Amazon Bedrock** | Amazon Nova Micro judges urgency, spots a second report of the same person, and orders volunteers by arrival time. It is called through **Strands Agents**, AWS's open-source agent library, with three tools: open reports nearby, volunteers on duty, shelters with beds. |
| **Amazon Transcribe** | Turns the voice report into text, detecting Hindi or English. |
| **Amazon DynamoDB** | One table for everything. Conditional writes and transactions make sure that when two volunteers tap at once, only one gets the job. Records expire after 30 days. |
| **Amazon S3** | Holds voice recordings so the volunteer can listen, and photos sent in the chat. A lifecycle rule deletes both after one day. |
| **Amazon Location Service** | Travel times from each volunteer to the person (route matrix), the streets from the volunteer to the person once they say yes (route, drawn on their map), a place name for reports from the web (reverse geocoding), and the address search and pin address when an NGO adds a shelter (place suggestions, reverse geocoding). |
| **Amazon CloudWatch Logs** | Logs for every function. |

</details>

The AI never has the last word. Code checks every plan the agent returns: it cannot change the location, name a
volunteer or shelter the tools did not return, or downgrade an emergency that the rules found. If Bedrock is
unavailable, rules in Hindi, Hinglish and English do the judging and help is still sent.

## More

<details>
<summary><b>Hard parts</b>: duplicate reports, two volunteers tapping at once, nobody answering</summary>

| Problem | How Raat handles it |
|---|---|
| Two people report the same person | The agent compares descriptions of open reports nearby. A per-area counter in DynamoDB makes the write fail if another report landed meanwhile, and the agent looks again. When unsure, it sends a second volunteer, since two volunteers is better than none. |
| Two volunteers tap yes at the same moment | One DynamoDB transaction that only succeeds while nobody holds the job. The one who tapped too late is told someone is already going; those who did not tap are not disturbed. |
| Nobody answers | When the request runs out, the next three nearest are asked. If nobody goes, the report shows on the NGO dashboard so a coordinator can ask again later in the night. |
| Shelter bed counts go stale | Older counts rank lower. A bed is held when a volunteer accepts, and "It's full" corrects the count for everyone and finds another shelter. |
| Speech at night is messy | "Mm, they are on my location, um, total one, they are awake but shivering" reaches the volunteer as **1 person · Awake · Shivering**. What wasn't said shows as "How many? Not said", so the volunteer checks. |

</details>

<details>
<summary><b>Privacy</b></summary>

- The dashboard never shows who made a report.
- A reporter's number goes only to the volunteer who took the job, and is deleted when the job is closed.
- Volunteers' numbers are seen only by their NGO, or by the Raat team for those without one.
- The chat shows no numbers: the reporter is "Person who reported", the volunteer their first name. Photos are
  drawn again on the phone, so where they were taken and the phone's details are left out, and the server cuts
  anything of that kind it still finds. Messages and photos are deleted after a day.
- Recordings are deleted after a day, everything else after 30 days.

</details>

<details>
<summary><b>Design</b>: the map, the knitted blanket, the sweater, two looks, the permission pop-up</summary>

The report, duty, request and job screens open on a map, as a ride app does: a pin where help comes, a circle
for how far a volunteer may be asked, a rough area before they say yes, and the route after. It is Mapbox, tilted
with buildings in 3D, at night in the dark look and by day in the light one. The Android app shows the same map page as the web app
(`web/map.html`), so there is one map to maintain. If the map cannot load, the blanket takes its place. To keep
it smooth on a phone, the app sends the map only what changed, the map redraws at most once a frame and rebuilds
a shape only when it differs, the map page draws at twice the screen's points rather than three times, and the
blanket rests while the map covers it.

A knitted blanket hangs behind the other screens and shows what is happening. Speaking a report knits it, one row a
second, so every report has its own pattern. It grows while volunteers are asked, unravels as a volunteer's
request runs out, and is finished with a fringe when help arrives. In an emergency it disappears and the screen
turns red. It is real cloth, drawn in code (`app/.../ui/Cloth.kt`, `web/js/cloth.js`), and you can drag it.

Everything else is knitted too, like a sweater: every surface is plain stockinette, the lines between things are
Fair Isle bands, and the bottom of the screen is finished with a ribbed hem (`app/.../ui/Sweater.kt`, `--knit` and
`--band` in `web/app.css`). The knit is faint, so words stay easy to read on a phone at night. Buttons are sewn onto
it in a solid colour, outlined in the colour of the words so they stand clear of the cloth in either look, with
nothing knitted on their faces (`embroidered()` in `app/.../ui/Motion.kt`, `.patch` in `web/app.css`). Round controls (profile, back, camera,
send) are real sweater buttons with a raised rim, and on the blanket counter the - and + are the thread pulled through
two or four buttonholes (`sweaterButton()`). Cards, such as what Raat understood and the NGO dashboard's, are patch
pockets: a ribbed opening along the top, sewn on down the sides and along the bottom (`pocket()`, `.card`).

There are two looks, a bottle-green sweater with cream words and a cream sweater with near-black green words; in
the light one the pink goes deeper and takes white words. Raat
follows the phone's setting unless one is picked under Look in the profile. Dark is the better one outdoors at
night. The colours are named by job (the cloth, the pockets, the buttons' yarn, the words), so each look sets them
once (`ui/theme/Color.kt`, `:root[data-theme=light]` in `web/app.css`); the blanket and the Fair Isle bands are
drawings, and keep their yarns in both.

There is no Report/Volunteer switch on the screen, since most people only ever do one of them. A volunteer opens on
their own side; the round profile button at the top is the way to report someone, to volunteer, or to an NGO's
dashboard.

On Android, Raat never shows Android's permission dialog cold. A pop-up rises first and says why, with a short
animation, and Android's dialog comes only after Allow. Allowing plays a landing and a tick and the pop-up closes
by itself; refusing says what to do instead (type the place, type the report). The first open only stops for
what the phone has not already allowed: location on the way in, the microphone on the way to reporting. The
same pop-up comes before tapping to speak without the microphone, after a report for notifications, and in the
volunteer introduction, which skips its permissions step when both are on. "Not now" is not asked again on
launch for twelve hours. The animations are Lottie files drawn in code in `design/lottie/make.py`.

The app and the web app are in Hindi and English, with a switch on every screen.

</details>

<details>
<summary><b>Deploy to AWS</b></summary>

```
cd backend
uv venv --python 3.13 .venv && uv pip install --python .venv/bin/python -r requirements-dev.txt
./deploy.sh you@example.com
```

`deploy.sh` builds with SAM, deploys the stack to us-east-1, prints the web app's address, and points the
Android app at it. For the map, put a Mapbox public token (it starts `pk.`) in `backend/.mapbox-token` first;
git ignores that file, and the token goes into the page when it is built. Restrict the token to your site's
address in your Mapbox account. Without a token the screens show the blanket instead. The deploying user needs the permissions in `backend/iam-deployer-policy.json`.

Then add the groups that approve volunteers:

```
.venv/bin/python ngo.py independent        # Raat's own group: volunteers with no NGO, and NGOs to check
.venv/bin/python ngo.py add "NGO name"      # an NGO; prints a coordinator link that works once
.venv/bin/python ngo.py link <id>           # a new coordinator link
.venv/bin/python ngo.py list
```

`./destroy.sh` removes the stack. `.venv/bin/python live_check.py` plays a whole report against the
deployed stack and deletes what it made.

</details>

<details>
<summary><b>Tests</b></summary>

```
cd backend && .venv/bin/python -m pytest       # 146 tests, including two volunteers tapping at once
./gradlew :app:testDebugUnitTest               # also draws every screen to app/build/screens
```

</details>

<details>
<summary><b>Not done yet</b></summary>

- Volunteers' phones check for requests every few seconds. Push notifications would save battery.
- On the web a volunteer has to keep the page open to be asked; the Android app is better for that.
- The Hindi needs a native speaker's review, and the emergency signs and first-aid lines a clinician's.

</details>

## Tools and credits

- Written with Claude Code (Anthropic) as the AI coding assistant.
- Strands Agents (Apache 2.0), lottie-web (MIT, `web/vendor/lottie-web-LICENSE.md`), Lottie for Android (Apache 2.0).
- Maps by Mapbox (Mapbox GL JS, loaded from Mapbox), map data from OpenStreetMap contributors.
- Font: Anek, SIL Open Font License (`app/src/main/assets/licenses`).
