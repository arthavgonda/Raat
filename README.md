<p align="center">
<picture>
<source media="(prefers-reduced-motion: reduce)" srcset="docs/raat-still.webp">
<img src="docs/raat.webp" alt="Raat, knitted into a green sweater by a rolling ball of pink yarn" width="100%">
</picture>
</p>

<h1 align="center">Raat · रात</h1>

<p align="center"><b>The nearest blanket for someone out in the cold.</b><br>
Say what you see, in Hindi or English. Three volunteers nearby are asked at once. The first to tap goes.</p>

<p align="center">
<a href="https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/"><picture><img src="docs/b-report.webp" alt="Report someone" height="50"></picture></a>
<a href="https://github.com/arthavgonda/Raat/releases/latest"><picture><img src="docs/b-android.webp" alt="Get the Android app" height="50"></picture></a>
<a href="https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/?ngo=new"><picture><img src="docs/b-ngo.webp" alt="Register an NGO" height="50"></picture></a>
<a href="#walk"><picture><img src="docs/b-walk.webp" alt="Walk through a night" height="50"></picture></a>
<a href="#aws"><picture><img src="docs/b-aws.webp" alt="How it runs on AWS" height="50"></picture></a>
</p>

<h2 align="center"><a name="problem"></a><picture><img src="docs/h-problem.webp" alt="The problem" width="100%"></picture></h2>

In a North Indian cold wave, someone sleeping outside without a blanket can get hypothermia in one night. People
walking past often want to help, but at that hour they don't know who to call. NGOs have blankets, volunteers and
shelter beds, but they don't hear about the person until morning, if at all.

Raat (रात, "night") connects the two in the minute after someone notices.

<p align="center">
<picture>
<source media="(prefers-reduced-motion: reduce)" srcset="docs/ring-still.webp">
<img src="docs/ring.webp" alt="Three phones ring at once. The middle one taps I'll go, and the other two go quiet." width="100%">
</picture>
<br><sub>Three phones ring at once. One taps "I'll go", and the other two go quiet.</sub>
</p>

<h2 align="center"><a name="walk"></a><picture><img src="docs/h-walk.webp" alt="Walk through a night" width="100%"></picture></h2>

**This part works like the app: tap the buttons.** It is 11 pm. Someone is asleep on the footpath, shivering. You
open Raat. There is no account and nothing to sign up for.

<p><picture><img src="docs/1-ask.webp" alt="Someone out in the cold? Tap and speak, or type instead." width="300"></picture></p>

<details>
<summary><picture><img src="docs/b-speak.webp" alt="Tap and speak" height="52"></picture></summary>

Hindi or English, however it comes out. While you talk, your voice knits the blanket at the top of the screen, so every report has its own pattern.

<p><picture><img src="docs/2-listening.webp" alt="Listening, with a ball of yarn knitting a blanket from the voice" width="300"></picture></p>

<details>
<summary><picture><img src="docs/b-send.webp" alt="Stop and send" height="52"></picture></summary>

Amazon Transcribe turns the voice into text. Amazon Nova Micro reads it, judges how urgent it is, and checks whether someone already reported the same person. Here it heard: an elderly man asleep by the road, shivering, no blanket. **Urgent.**

<p><picture><img src="docs/3-finding.webp" alt="Finding a volunteer. Marked urgent." width="300"></picture></p>

<details>
<summary><picture><img src="docs/b-offers.webp" alt="See what the volunteers get" height="52"></picture></summary>

You are now **Imran**, a volunteer with one blanket, a few streets away. Your phone rings. So do two others. The edge of **I'll go** runs out with the time, and you see only roughly where the person is.

<p><picture><img src="docs/4-request.webp" alt="Can you go? Urgent, 1 person, asleep, elderly, shivering. 38 seconds left." width="300"></picture></p>

<details>
<summary><picture><img src="docs/b-go.webp" alt="I will go" height="52"></picture></summary>

You have the job, and now you see the exact spot: the streets to it, the reporter's own recording, a shelter with a bed held for them, and an anonymous chat with whoever reported.

<p><picture><img src="docs/5-on-the-way.webp" alt="On your way, with the route on the map and a shelter nearby" width="300"></picture></p>

The person who reported sees this:

<p><picture><img src="docs/coming.webp" alt="7 min. Imran is coming." width="220"></picture></p>

<details>
<summary><picture><img src="docs/b-arrived.webp" alt="I have arrived" height="52"></picture></summary>

Imran finds the person and settles the blanket. People often find more than one person there, so the app asks how many blankets were given.

<p><picture><img src="docs/6-how-did-it-go.webp" alt="How did it go? Gave them a blanket, took them to the shelter, and more" width="300"></picture></p>

<details>
<summary><picture><img src="docs/b-gave.webp" alt="Gave them a blanket" height="52"></picture></summary>

The person who reported sees how it ended. The NGO sees it on its map. The report is closed, and the phone number, if one was left, is deleted.

<p><picture><img src="docs/7-thanks.webp" alt="Thank you for stopping. They have a blanket now." width="300"></picture></p>

<p>That is one night. <b>If you see someone out in the cold tonight:</b></p>
<p><a href="https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/"><picture><img src="docs/b-report.webp" alt="Report someone" height="60"></picture></a></p>

</details>

</details>

</details>

<details>
<summary><picture><img src="docs/b-late.webp" alt="I tapped too late" height="52"></picture></summary>

Someone else tapped first, and you are told it was taken. The volunteers who did not tap are told nothing: the request just disappears from their phones, silently. Go back up and tap **I'll go** a little faster.

</details>

<details>
<summary><picture><img src="docs/b-none.webp" alt="Nobody answers" height="52"></picture></summary>

When the time runs out, the next three nearest are asked. If nobody goes, the report stays on the NGO dashboard, and a coordinator can press **Ask again** later in the night.

</details>

</details>

</details>

</details>

<details>
<summary><picture><img src="docs/b-not-waking.webp" alt="They are not waking up" height="52"></picture></summary>

Not waking up, not breathing, blue lips: this is not a job for a blanket. The whole app turns red and says one thing first. You can still send a volunteer as well.

<p><picture><img src="docs/call-112.webp" alt="Call 112 now. This sounds like a medical emergency." width="300"></picture></p>

Go back up and tap **Tap and speak** to see the other way a night can go.

</details>


<h2 align="center"><a name="who"></a><picture><img src="docs/h-who.webp" alt="Who uses it" width="100%"></picture></h2>

<p align="center">
<img src="docs/2-listening.webp" alt="Reporting by voice" width="23%">
<img src="docs/4-request.webp" alt="A volunteer's request" width="23%">
<img src="docs/5-on-the-way.webp" alt="A volunteer on the way" width="23%">
<img src="docs/7-thanks.webp" alt="The reporter is thanked" width="23%">
</p>
<p align="center"><img src="docs/dashboard.webp" alt="The NGO dashboard: tonight's reports on a map, a report opened beside it, and the steps it went through" width="98%">
<br><sub>The NGO dashboard, in the dark look. The phones above are in the light look. All screens show demo data. Click one to see it large.</sub></p>

Unfold a pocket to read more.

<details>
<summary><picture><img src="docs/w-passer.webp" alt="Someone passing by" width="300"></picture></summary>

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
<summary><picture><img src="docs/w-volunteer.webp" alt="A volunteer" width="300"></picture></summary>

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
<summary><picture><img src="docs/w-ngo.webp" alt="An NGO coordinator" width="300"></picture></summary>

A web dashboard for their area: tonight's reports, volunteers on duty and shelters on a real map (tap a report
to open it), free beds, and a button to ask volunteers again when nobody went. To add a shelter they search its
address or a landmark near it (Amazon Location suggests places), or tap the map, then drag the pin onto the door;
the address under the pin is shown so they can check it. "Use where I am now" works too, when they are there.

</details>

<details>
<summary><picture><img src="docs/w-anyone.webp" alt="Anyone can volunteer" width="300"></picture></summary>

The first thing asked is "Are you part of an NGO?". With an NGO, they enter its code.
Without one, no code is needed: they give a name and a phone number and can go on duty at once, in
Raat's own group, and the Raat team can take anyone out from its dashboard. Before saying yes they see only a
rough area; the exact spot comes after. An NGO's code is only for joining that NGO, whose coordinator approves
its own people.

Volunteers learn where people sleep, so each one, and each coordinator, confirms an email with a 6-digit code. (A
deployment of your own asks for it with `EMAIL_CODES=on ./deploy.sh`.) It is asked once, between their details and joining, and again only on a
new phone, which brings their old place back. A volunteer's old phone is then signed out; an NGO's dashboard stays open
on both. Whoever joined before it was switched on gets a pop-up; someone already out on duty is not stopped for it.
Someone an NGO removed can't come back by joining again: they wait for a coordinator to approve them. Reporting someone
never asks for anything.

</details>

<details>
<summary><picture><img src="docs/w-register.webp" alt="An NGO registers itself" width="300"></picture></summary>

An NGO registers itself on the website or in the app ("Run an NGO? Register it", in the profile) and gets its
dashboard and join code at once. In the app the sign-up and the dashboard open on a page inside it, in the app's
look and language; they are the web app's own pages, so there is one dashboard to keep. The beds it
adds are offered to volunteers at once. Nobody checks an NGO that signs itself up, so its dashboard shows a report as a
volunteer sees it before saying yes: what is needed, and a circle a few streets wide. It gets the exact spot once one
of its own volunteers goes.

</details>


<h2 align="center"><a name="report"></a><picture><img src="docs/h-report.webp" alt="Inside one report" width="100%"></picture></h2>

```mermaid
%%{init: {"theme": "base", "themeVariables": {"fontFamily": "ui-sans-serif, system-ui, sans-serif", "primaryColor": "#1C5747", "primaryTextColor": "#F6EEDF", "primaryBorderColor": "#F6EEDF", "lineColor": "#E0689A", "secondaryColor": "#124B3C", "tertiaryColor": "#124B3C", "edgeLabelBackground": "#124B3C", "textColor": "#F6EEDF", "actorBkg": "#FF86B4", "actorBorder": "#C2557F", "actorTextColor": "#33071C", "actorLineColor": "#E0689A", "signalColor": "#FF86B4", "signalTextColor": "#F6EEDF", "labelBoxBkgColor": "#F9C846", "labelBoxBorderColor": "#F9C846", "labelTextColor": "#33071C", "loopTextColor": "#F9C846", "sequenceNumberColor": "#33071C"}}}%%
sequenceDiagram
    autonumber
    actor P as Passer-by
    participant R as Raat on AWS
    actor V as Volunteers nearby
    actor N as NGO dashboard
    rect rgb(18, 75, 60)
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
    end
```

<h2 align="center"><a name="join"></a><picture><img src="docs/h-join.webp" alt="How NGOs join in" width="100%"></picture></h2>

An NGO [registers here](https://u1mjskk7fc.execute-api.us-east-1.amazonaws.com/?ngo=new) and its dashboard opens at once, with a join link, a code, and one
**Share the join link** button. It works as YouTube's Share does: Android's share sheet in the app, the phone's own in
a phone's browser, and on a computer a box with WhatsApp, Telegram, Messages, Email, Facebook and X, and the link with
a Copy button. The message says which NGO is asking, what volunteering means, and the code.

```mermaid
%%{init: {"theme": "base", "themeVariables": {"fontFamily": "ui-sans-serif, system-ui, sans-serif", "primaryColor": "#1C5747", "primaryTextColor": "#F6EEDF", "primaryBorderColor": "#F6EEDF", "lineColor": "#E0689A", "secondaryColor": "#124B3C", "tertiaryColor": "#124B3C", "edgeLabelBackground": "#124B3C", "textColor": "#F6EEDF", "actorBkg": "#FF86B4", "actorBorder": "#C2557F", "actorTextColor": "#33071C", "actorLineColor": "#E0689A", "signalColor": "#FF86B4", "signalTextColor": "#F6EEDF", "labelBoxBkgColor": "#F9C846", "labelBoxBorderColor": "#F9C846", "labelTextColor": "#33071C", "loopTextColor": "#F9C846", "sequenceNumberColor": "#33071C"}}}%%
flowchart TD
    A["NGO dashboard: Share the join link<br/>to any app, or copy it"] --> B{"Does the volunteer<br/>have the Raat app?"}
    B -- Yes --> C["The link opens the app on<br/>Volunteer with your NGO, code filled in"]
    B -- No --> D["The link opens the website on<br/>the same page, code filled in"]
    C --> E["They give their name, phone number and blankets, and join"]
    D --> E
    E --> F["They appear on the dashboard under Waiting for you"]
    F --> G["The coordinator calls to check it's them, and taps Approve"]
    G --> H["They go on duty, and Raat asks them when someone near them needs a blanket"]
    classDef pink fill:#FF86B4,stroke:#C2557F,color:#33071C
    classDef wool fill:#F6EEDF,stroke:#B9AC93,color:#33071C
    class A,H pink
    class B wool
```

The Android app opens these links because the site serves `/.well-known/assetlinks.json` with the app's signing
certificate. A coordinator's own link opens their dashboard inside the app the same way.

<h2 align="center"><a name="aws"></a><picture><img src="docs/h-aws.webp" alt="Built on AWS" width="100%"></picture></h2>

Everything runs serverless in us-east-1 and is defined in one AWS SAM template, [`backend/template.yaml`](backend/template.yaml).

```mermaid
%%{init: {"theme": "base", "themeVariables": {"fontFamily": "ui-sans-serif, system-ui, sans-serif", "primaryColor": "#1C5747", "primaryTextColor": "#F6EEDF", "primaryBorderColor": "#F6EEDF", "lineColor": "#E0689A", "secondaryColor": "#124B3C", "tertiaryColor": "#124B3C", "edgeLabelBackground": "#124B3C", "textColor": "#F6EEDF", "actorBkg": "#FF86B4", "actorBorder": "#C2557F", "actorTextColor": "#33071C", "actorLineColor": "#E0689A", "signalColor": "#FF86B4", "signalTextColor": "#F6EEDF", "labelBoxBkgColor": "#F9C846", "labelBoxBorderColor": "#F9C846", "labelTextColor": "#33071C", "loopTextColor": "#F9C846", "sequenceNumberColor": "#33071C"}}}%%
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
    classDef pink fill:#FF86B4,stroke:#C2557F,color:#33071C
    classDef wool fill:#F6EEDF,stroke:#B9AC93,color:#33071C
    class APP,WEB pink
    class DB,S3 wool
```

<details>
<summary><picture><img src="docs/w-aws.webp" alt="What each AWS service does" width="300"></picture></summary>

| | AWS service | What it does in Raat |
|---|---|---|
| <picture><img src="docs/aws/lambda.svg" alt="" width="36"></picture> | **AWS Lambda** | Four functions, Python 3.13 on arm64. `ApiFunction` handles every call from the app and the web app. `WorkerFunction` runs the steps of the dispatch workflow: transcribing, picking volunteers, sending and expiring requests. `AgentFunction` is the dispatcher agent. `SiteFunction` serves the web app. |
| <picture><img src="docs/aws/gw.svg" alt="" width="36"></picture> | **Amazon API Gateway** | One HTTP API for the Android app, the web app and the NGO dashboard. |
| <picture><img src="docs/aws/sfn.svg" alt="" width="36"></picture> | **AWS Step Functions** | One workflow run per report: transcribe, judge, ask volunteers, wait, ask more, wait for arrival. The waits use task tokens, so the workflow pauses until a volunteer taps yes or arrives. |
| <picture><img src="docs/aws/bedrock.svg" alt="" width="36"></picture> | **Amazon Bedrock** | Amazon Nova Micro judges urgency, spots a second report of the same person, and orders volunteers by arrival time. It is called through **Strands Agents**, AWS's open-source agent library, with three tools: open reports nearby, volunteers on duty, shelters with beds. |
| <picture><img src="docs/aws/transcribe.svg" alt="" width="36"></picture> | **Amazon Transcribe** | Turns the voice report into text, detecting Hindi or English. |
| <picture><img src="docs/aws/ddb.svg" alt="" width="36"></picture> | **Amazon DynamoDB** | One table for everything. Conditional writes and transactions make sure that when two volunteers tap at once, only one gets the job. Reports expire after 30 days. |
| <picture><img src="docs/aws/s3.svg" alt="" width="36"></picture> | **Amazon S3** | Holds voice recordings so the volunteer can listen, and photos sent in the chat. A lifecycle rule deletes both after one day. |
| <picture><img src="docs/aws/loc.svg" alt="" width="36"></picture> | **Amazon Location Service** | Travel times from each volunteer to the person (route matrix), the streets from the volunteer to the person once they say yes (route, drawn on their map), a place name for reports from the web (reverse geocoding), and the address search and pin address when an NGO adds a shelter (place suggestions, reverse geocoding). |
| | **Amazon CloudWatch Logs** | Logs for every function. |

</details>


> **The AI never has the last word.** Code checks every plan the agent returns: it cannot change the location, name a
> volunteer or shelter the tools did not return, or downgrade an emergency that the rules found. If Bedrock is
> unavailable, rules in Hindi, Hinglish and English do the judging and help is still sent.

<h2 align="center"><a name="more"></a><picture><img src="docs/h-more.webp" alt="More to unfold" width="100%"></picture></h2>

| Part | Where |
|---|---|
| **Android app** | [`app/`](app/) (Kotlin, Jetpack Compose) |
| **Web app and NGO dashboard** | [`web/`](web/) (plain JavaScript) |
| **Backend** | [`backend/`](backend/) (Python on AWS Lambda) |

<details>
<summary><picture><img src="docs/w-hard.webp" alt="Hard parts: duplicate reports, two volunteers tapping at once, nobody answering" width="300"></picture></summary>

| Problem | How Raat handles it |
|---|---|
| Two people report the same person | The agent compares descriptions of open reports nearby. A per-area counter in DynamoDB makes the write fail if another report landed meanwhile, and the agent looks again. When unsure, it sends a second volunteer, since two volunteers is better than none. |
| Two volunteers tap yes at the same moment | One DynamoDB transaction that only succeeds while nobody holds the job. The one who tapped too late is told someone is already going; those who did not tap are not disturbed. |
| Who counts as nearby | Volunteers are found by map cell, then by distance: 3 km first, then 5, then 8. A walker is never asked beyond 2 km, a cyclist 5, a rider 8. Road time has the last word: over 40 minutes away, as across a river, and they are not asked. |
| Nobody answers | When the request runs out, the next three nearest are asked. If nobody goes, the report shows on the NGO dashboard so a coordinator can ask again later in the night. |
| Shelter bed counts go stale | Older counts rank lower. A bed is held when a volunteer accepts, and "It's full" corrects the count for everyone and finds another shelter. |
| Speech at night is messy | "Mm, they are on my location, um, total one, they are awake but shivering" reaches the volunteer as **1 person · Awake · Shivering**. What wasn't said shows as "How many? Not said", so the volunteer checks. |

</details>

<details>
<summary><picture><img src="docs/w-privacy.webp" alt="Privacy" width="300"></picture></summary>

- The dashboard never shows who made a report.
- A reporter's number goes only to the volunteer who took the job, and is deleted when the job is closed.
- Volunteers' numbers are seen only by their NGO, or by the Raat team for those without one.
- The chat shows no numbers: the reporter is "Person who reported", the volunteer their first name. Photos are
  drawn again on the phone, so where they were taken and the phone's details are left out, and the server cuts
  anything of that kind it still finds. Messages and photos are deleted after a day.
- Recordings are deleted after a day, and reports after 30 days.
- A volunteer's name and phone number are kept until they press **Delete my details** in their profile. Reports they
  helped with keep their first name until those are deleted. An NGO's contact goes when the person who registered it
  does the same. Someone an NGO removed leaves a mark saying so, and nothing
  else.
- Raat keeps no email address: only a hash, to know someone again on a new phone, and a
  masked copy (`a•••a@gmail.com`) to show them. Amazon Cognito holds the address and a first name to send the code,
  and is told to delete them once it is confirmed. One that never is goes after a day, the next time anyone asks for
  a code.

</details>

<details>
<summary><picture><img src="docs/w-design.webp" alt="Design: the map, the knitted blanket, the sweater, two looks" width="300"></picture></summary>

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
<summary><picture><img src="docs/w-deploy.webp" alt="Deploy to AWS" width="300"></picture></summary>

```
cd backend
uv venv --python 3.13 .venv && uv pip install --python .venv/bin/python -r requirements-dev.txt
./deploy.sh you@example.com
```

`deploy.sh` builds with SAM, deploys the stack to us-east-1, prints the web app's address, and points the
Android app at it. For the map, put a Mapbox public token (it starts `pk.`) in `backend/.mapbox-token` first;
git ignores that file, and the token goes into the page when it is built. Restrict the token to your site's
address in your Mapbox account. Without a token the screens show the blanket instead. The deploying user needs the permissions in `backend/iam-deployer-policy.json`.

To ask volunteers and coordinators to confirm an email, deploy with `EMAIL_CODES=on ./deploy.sh`; it is remembered, and
`EMAIL_CODES=off` takes it away again. Cognito's own emails are free but stop at 50 a day for the whole AWS account.

Then add the groups that approve volunteers:

```
.venv/bin/python ngo.py independent        # Raat's own group: volunteers with no NGO
.venv/bin/python ngo.py add "NGO name"      # an NGO; prints a coordinator link that works once
.venv/bin/python ngo.py link <id>           # a new coordinator link
.venv/bin/python ngo.py list
```

`./destroy.sh` removes the stack. `.venv/bin/python live_check.py` plays a whole report against the
deployed stack and deletes what it made.

</details>

<details>
<summary><picture><img src="docs/w-tests.webp" alt="Tests" width="300"></picture></summary>

```
cd backend && .venv/bin/python -m pytest       # 178 tests, including two volunteers tapping at once
./gradlew :app:testDebugUnitTest               # also draws every screen to app/build/screens
```

</details>

<!-- <details>
<summary><picture><img src="docs/w-todo.webp" alt="Not done yet" width="300"></picture></summary>

- Volunteers' phones check for requests every few seconds. Push notifications would save battery.
- With Cognito's own emails, about 45 email codes can go out a day, so about 45 people can join; more needs Amazon SES.
  A volunteer's phone number is never checked.
- On the web a volunteer has to keep the page open to be asked; the [Android app](https://github.com/arthavgonda/Raat/releases/latest) is better for that.
- The Hindi needs a native speaker's review, and the emergency signs and first-aid lines a clinician's.

</details>


### Tools and credits

- Written with Claude Code (Anthropic) as the AI coding assistant.
- Strands Agents (Apache 2.0), lottie-web (MIT, `web/vendor/lottie-web-LICENSE.md`), Lottie for Android (Apache 2.0).
- Maps by Mapbox (Mapbox GL JS, loaded from Mapbox), map data from OpenStreetMap contributors.
- Font: Anek, SIL Open Font License (`app/src/main/assets/licenses`).
- AWS service icons by Amazon Web Services. The knitted pictures on this page are drawn in code with three.js, from the app's own screens. -->

<p align="center"><picture><img src="docs/foot.webp" alt="" width="100%"></picture></p>
