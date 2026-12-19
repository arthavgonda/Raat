package com.example.raat

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Both languages live in code, not res/values-hi, because the switch is a button on the first
 * screen and must also reach notifications. A missing translation fails to compile.
 */
class Strings(
    val tabReport: String, val tabVolunteer: String, val dutySeen: (String) -> String,
    val segReport: String, val segVolunteer: String,
    val profile: String, val noAccount: String, val volunteerAt: (String) -> String, val waitingFor: (String) -> String,
    val meReport: String, val meReportSub: String, val meVolunteering: String, val meVolunteeringSub: String, val meJoinSub: String,
    val close: String,
    val chatAnon: String, val chatPhotos: String, val chatPicked: (Int) -> String, val chatRemove: String,
    val look: String, val lookAuto: String, val lookLight: String, val lookDark: String,
    val mapHere: String, val mapAsking: String, val mapComing: (Int) -> String, val mapThere: String,
    val mapYou: String, val mapArea: String, val mapPerson: String,
    val registerNgo: String, val inNgo: String, val inNgoYes: String, val inNgoNo: String, val onOwn: String,
    val understood: String, val reading: String, val byAgent: String, val byRules: String, val heardBy: String,
    val deciding: (Int, Int) -> String, val saidYes: (String) -> String,
    val askTitle: String, val askBody: String, val tapToSpeak: String, val typeInstead: String,
    val typeHint: String, val send: String, val cancel: String, val sendNow: String,
    val listening: String, val sayThis: List<String>,
    val locating: String, val locationOff: String, val turnOn: String, val accurateTo: (Int) -> String,
    val notWaking: String, val call112: String,
    val sending: String, val sendingBody: String,
    val failLocation: String, val failNetwork: String, val failLimit: String, val failBusy: String,
    val failMic: String, val retry: String, val micNeeded: String,
    val stReceived: String, val stReceivedBody: String, val stLooking: String, val stLookingBody: String,
    val stOffered: String, val stOfferedBody: String,
    val stClaimed: (String) -> String, val stClaimedBody: (Int) -> String, val stClaimedSoon: String,
    val stArrived: String, val stArrivedBody: (String) -> String,
    val stResolved: String, val outcome: (String) -> String,
    val stUnfilled: String, val stUnfilledBody: String,
    val mergedNote: String, val youSaid: String, val newReport: String, val keepWatching: String,
    val step: (Step) -> String?,
    val emTitle: String, val emBody: String, val emTell: String, val emSteps: List<String>,
    val emVolunteer: String,
    val joinTitle: String, val joinBody: String, val yourName: String, val inviteCode: String,
    val inviteHelp: String, val blanketsYouHave: String, val join: String, val badInvite: String,
    val yourPhone: String, val phoneHelp: String, val badPhone: String, val alreadyVolunteer: String, val removed: String,
    val pendingTitle: (String) -> String, val pendingBody: String, val pendingLeave: String, val otherCode: String,
    val offDuty: String, val offDutyBody: String, val goOnDuty: String, val onDuty: String,
    val onDutyBody: String, val endDuty: String, val noBlankets: String, val needLocation: String,
    val blankets: (Int) -> String,
    val offerTitle: String, val urgency: (String) -> String, val away: (Int?, Int) -> String,
    val people: (Int) -> String, val tags: Map<String, String>, val unsaidPeople: String, val unsaidAwake: String,
    val askedTogether: (Int) -> String, val accept: String, val decline: String, val seconds: String, val minutes: String,
    val taken: String, val expired: String,
    val chatWith: (String) -> String, val chatWithReporter: String, val chatTitle: String, val chatNote: String, val chatHint: String,
    val chatSend: String, val chatPhoto: String, val chatReporter: String, val chatVolunteer: String, val chatClosed: String,
    val chatStartReporter: (String) -> String, val chatStartVolunteer: String, val chatPhotoSent: String, val badPhoto: String,
    val jobTitle: String, val playRecording: String, val stopRecording: String, val navigate: String,
    val arrived: String, val maybeDuplicate: String, val alsoReported: (Int) -> String,
    val shelterHeld: String, val noShelter: String, val shelterFull: String, val bedsAge: (Int) -> String,
    val cantMakeIt: String, val howDidItGo: String, val outBlanket: String, val outShelter: String,
    val outRefused: String, val outNotFound: String, val bedsLeft: String, val done: String, val skip: String,
    val offline: String, val ntWatching: String, val ntOnDuty: String,
    val chOffers: String, val chUpdates: String, val chWatching: String,
    val obWelcome: String, val obWelcomeBody: String, val obLanguage: String, val obStart: String, val obNext: String,
    val obStep: (Int, Int) -> String,
    val travelTitle: String, val travelBody: String, val travelModes: Map<String, String>, val travelReach: (String) -> String,
    val permsTitle: String, val permsBody: String, val permLocation: String, val permLocationWhy: String,
    val permNotify: String, val permNotifyWhy: String, val permAllow: String, val permOn: String,
    val howTitle: String, val howSteps: List<String>, val obFinish: String,
    val upTitle: String, val upBody: String, val upLater: String, val back: String, val notNow: String,
    val firstTitle: String, val firstBody: String, val firstReport: String, val firstVolunteer: String,
    val choiceTitle: String, val tryAgain: String,
    /** The permission pages: asking, then allowed or refused. */
    val pLocation: PermText, val pLocationDuty: PermText, val pMic: PermText, val pNotify: PermText,
    /** The reporter's number, for the volunteer who goes. */
    val cbAsk: String, val cbShare: String, val cbShared: (String) -> String, val cbTakeBack: String, val cbWho: String,
    val cbLeft: String, val whatsapp: String,
)

data class PermText(val ask: String, val askWhy: String, val yes: String, val yesWhy: String, val no: String, val noWhy: String)

private fun far(m: Int, metres: String, km: String) =
    if (m < 950) "${(m + 25) / 50 * 50} $metres" else "%.1f $km".format(Locale.ENGLISH, m / 1000.0)

val English = Strings(
    tabReport = "Report someone", tabVolunteer = "Volunteer", dutySeen = { "While you're on duty, $it can see where you are." },
    askTitle = "Someone out\nin the cold?",
    askBody = "Say what you see. Raat finds a volunteer with a blanket and tells you when they arrive.",
    tapToSpeak = "Tap and speak", typeInstead = "Type instead",
    segReport = "Report", segVolunteer = "Volunteer",
    profile = "Your profile", noAccount = "You don't need an account to report someone.",
    volunteerAt = { if (it.isBlank()) "Volunteer with Raat" else "Volunteer with $it" }, waitingFor = { "Waiting for $it to approve you" },
    meReport = "Report someone", meReportSub = "Tell Raat about someone out in the cold",
    meVolunteering = "Volunteering", meVolunteeringSub = "Your duty and requests", meJoinSub = "Help people near you with a blanket",
    close = "Close",
    chatAnon = "Anonymous, no numbers shared", chatPhotos = "Add photos", chatPicked = { "$it of 4" }, chatRemove = "Remove this photo",
    look = "Look", lookAuto = "Like the phone", lookLight = "Light", lookDark = "Dark",
    mapHere = "Help comes here", mapAsking = "Asking volunteers", mapComing = { "Help in $it min" }, mapThere = "Help is there",
    mapYou = "You", mapArea = "Somewhere here", mapPerson = "They are here",
    registerNgo = "Run an NGO? Register it on the website", inNgo = "Are you part of an NGO?",
    inNgoYes = "Yes, I have its code", inNgoNo = "No, on my own", onOwn = "You can start helping right away.",
    understood = "What Raat understood", reading = "Reading what you said", byAgent = "Read by an AI agent on Amazon Bedrock",
    byRules = "Read by Raat's rules", heardBy = "Heard by Amazon Transcribe",
    deciding = { waiting, no -> "$waiting deciding" + if (no > 0) ", $no can't go" else "" }, saidYes = { "$it said yes" },
    typeHint = "Where are they, and how do they look?",
    send = "Send", cancel = "Cancel", sendNow = "Stop and send",
    listening = "Listening", sayThis = listOf("Where exactly are they?", "How many people?", "Are they awake? Shivering?"),
    locating = "Finding your location", locationOff = "Location is off", turnOn = "Turn on",
    accurateTo = { "accurate to $it m" },
    notWaking = "Not waking up, or not breathing?", call112 = "Call 112",
    sending = "Sending", sendingBody = "Keep the app open for a moment.",
    failLocation = "We need your location to send someone. Turn it on, then try again.",
    failNetwork = "Not sent yet. Your report is saved. Check your signal and try again.",
    failLimit = "You've reached today's limit for reports. If someone is in danger, call 112.",
    failBusy = "Raat can't take more reports right now. Please call 112.",
    failMic = "The microphone didn't record. Try again, or type instead.",
    retry = "Try again", micNeeded = "Allow the microphone to speak, or type instead.",
    stReceived = "Got it", stReceivedBody = "Reading your report.",
    stLooking = "Finding a volunteer", stLookingBody = "If nobody is free nearby, we look further out.",
    stOffered = "Asking volunteers nearby", stOfferedBody = "The first to say yes goes. If nobody answers in a minute, we ask more.",
    stClaimed = { "$it is coming" }, stClaimedBody = { "About $it min away, with a blanket." },
    stClaimedSoon = "Should be there any moment.",
    stArrived = "Help has arrived", stArrivedBody = { "$it is with them now." },
    stResolved = "Thank you for stopping",
    outcome = { o ->
        when (o) {
            "BLANKET" -> "They have a blanket now."
            "SHELTER" -> "They are in a shelter now."
            "REFUSED" -> "The volunteer met them. They chose to stay where they are."
            else -> "The volunteer searched but couldn't find them. If you still see them, report again."
        }
    },
    stUnfilled = "No volunteer is free",
    stUnfilledBody = "We asked everyone nearby and nobody could come. If they are in danger, call 112.",
    mergedNote = "Someone else already reported this person, so help was already being arranged.",
    youSaid = "What we heard", newReport = "Report someone else",
    keepWatching = "You can leave now. We'll notify you.",
    step = {
        when (it.code) {
            "RECEIVED" -> "Report received"
            "JOINED" -> "Someone else reported them too"
            "OFFERED" -> if (it.n > 1) "Asked ${it.n} volunteers at once" else "Asked a volunteer"
            "NO_REPLY" -> "No answer yet, asking more"
            "DECLINED" -> "They couldn't go, asking more"
            "NOBODY_YET" -> "Nobody free nearby, looking further"
            "ACCEPTED" -> "${it.name} accepted"
            "RELEASED", "NO_SHOW" -> "They couldn't make it, asking again"
            "ARRIVED" -> "${it.name} arrived"
            "RESOLVED" -> "Finished"
            "UNFILLED" -> "Nobody was available"
            "EMERGENCY" -> "Needs an ambulance"
            "AGAIN" -> "${it.name} asked volunteers again"
            else -> null
        }
    },
    emTitle = "Call 112 now", emBody = "This sounds like a medical emergency. An ambulance comes first.",
    emTell = "Tell them where you are",
    emSteps = listOf("Stay with them if it is safe.", "Cover them with anything dry.",
        "No food or drink unless they are fully awake."),
    emVolunteer = "Send a volunteer as well",
    joinTitle = "Volunteer tonight", joinBody = "Carry a blanket. We ask you only when someone nearby needs one.",
    yourName = "Your first name", inviteCode = "Your NGO's code", inviteHelp = "Ask your NGO's coordinator for it.",
    yourPhone = "Your phone number", phoneHelp = "Only your NGO, or Raat if you have none, sees it",
    badPhone = "Check the number. It needs at least 10 digits.", alreadyVolunteer = "You already volunteer with another group.",
    removed = "Your NGO has removed you as a volunteer.", pendingTitle = { "Waiting for $it" },
    pendingBody = "They'll check it's you, usually with a call. This screen changes as soon as they say yes.",
    pendingLeave = "You can close the app and come back later.", otherCode = "Use a different code",
    blanketsYouHave = "Blankets with you", join = "Join", badInvite = "That code isn't right. Check it with your group.",
    offDuty = "You're off duty", offDutyBody = "Go on duty when you have a blanket and can travel.",
    goOnDuty = "Go on duty", onDuty = "You're on duty",
    onDutyBody = "Your phone will buzz when someone nearby needs help.", endDuty = "End duty",
    noBlankets = "Add a blanket to go on duty.", needLocation = "Turn on location to go on duty.",
    blankets = { if (it == 1) "1 blanket" else "$it blankets" },
    offerTitle = "Can you go?",
    urgency = { when (it) { "critical" -> "Very urgent"; "high" -> "Urgent"; else -> "Needs help" } },
    away = { min, m -> (if (min == null) "" else "$min min, ") + far(m, "m", "km") },
    people = { if (it == 1) "1 person" else "$it people" },
    tags = mapOf(
        "awake" to "Awake", "asleep" to "Asleep", "baby" to "Baby", "child" to "Child", "elderly" to "Elderly",
        "pregnant" to "Pregnant", "shivering" to "Shivering", "wet" to "Wet clothes", "sick" to "Sick", "injured" to "Hurt",
        "no_blanket" to "No blanket", "barefoot" to "Barefoot", "hungry" to "Hungry",
    ),
    unsaidPeople = "How many? Not said", unsaidAwake = "Awake? Not said",
    askedTogether = { "You and ${it - 1} ${if (it == 2) "other" else "others"} nearby were asked. The first to say yes goes." },
    accept = "I'll go", decline = "Can't go", seconds = "sec", minutes = "min",
    taken = "Another volunteer got there first. Thank you.", expired = "That request has closed.",
    chatWith = { "Message $it" }, chatWithReporter = "Message the person who reported", chatTitle = "Anonymous chat",
    chatNote = "No numbers are shared. Messages and photos are deleted after a day.", chatHint = "Write a message",
    chatSend = "Send", chatPhoto = "Send a photo", chatReporter = "Person who reported", chatVolunteer = "Volunteer",
    chatClosed = "This chat has ended.",
    chatStartReporter = { "Tell $it anything that helps find the person: a landmark, what they are wearing, a photo of the spot." },
    chatStartVolunteer = "Ask anything that helps you find them. They can send a photo of the spot.",
    chatPhotoSent = "Sent a photo", badPhoto = "That photo couldn't be sent. Try another one.",
    jobTitle = "On your way", playRecording = "Listen", stopRecording = "Stop",
    navigate = "Google Maps", arrived = "I've arrived",
    maybeDuplicate = "There may be another report close by. Check around.",
    alsoReported = { "reported by $it people" },
    shelterHeld = "A bed is held here", noShelter = "No shelter bed is free nearby",
    shelterFull = "It's full",
    bedsAge = { if (it < 180) "Beds checked ${if (it < 60) "$it min" else "${it / 60} h"} ago" else "Beds last checked ${it / 60} h ago. Call first." },
    cantMakeIt = "I can't make it", howDidItGo = "How did it go?",
    outBlanket = "Gave them a blanket", outShelter = "Took them to the shelter",
    outRefused = "They didn't want help", outNotFound = "Couldn't find them",
    bedsLeft = "How many beds are left there?", done = "Done", skip = "I don't know",
    offline = "No connection. Trying again.",
    ntWatching = "Following your report", ntOnDuty = "On duty",
    obWelcome = "Keep someone warm tonight",
    obWelcomeBody = "When someone near you is out in the cold, Raat asks a few volunteers close by. Setting up takes two minutes.",
    obLanguage = "Language", obStart = "Start", obNext = "Next", obStep = { i, n -> "Step $i of $n" },
    travelTitle = "How do you get around?",
    travelBody = "So we only ask you for people you can reach in time, and tell them how long you'll take.",
    travelModes = mapOf("foot" to "On foot", "cycle" to "Cycle", "bike" to "Scooter or motorbike", "car" to "Car"),
    travelReach = { when (it) { "foot" -> "We'll ask you for people up to 2 km away"; "cycle" -> "We'll ask you for people up to 5 km away"; else -> "We'll ask you for people up to 15 km away" } },
    permsTitle = "Two permissions", permsBody = "Raat needs these so a request can reach you.",
    permLocation = "Location", permLocationWhy = "Used while you're on duty, to find who is closest to the person.",
    permNotify = "Notifications", permNotifyWhy = "So your phone rings when someone nearby needs a blanket, even with the app closed.",
    permAllow = "Allow", permOn = "Allowed",
    howTitle = "How a request works",
    howSteps = listOf("Up to three volunteers near the person are asked at the same time.",
        "The first to say yes goes. The others are told someone is on the way.",
        "Saying no is fine. We ask the next person.",
        "If someone isn't waking up or isn't breathing, call 112 first."),
    obFinish = "I'm ready",
    choiceTitle = "What would you like to do?", tryAgain = "Try again",
    pLocation = PermText(
        "Where are you?", "Raat sends help to the spot where you are. It's used only when you report, or while you're on duty.",
        "Location is on", "Help will come to where you are.",
        "No location", "That's fine. When you report, type where the person is instead.",
    ),
    pLocationDuty = PermText(
        "Where are you on duty?", "Used only while you're on duty, to find who is closest to the person.",
        "Location is on", "Raat can ask you when someone near you needs help.",
        "No location", "Raat can't ask you without it. You can turn it on in settings before you go on duty.",
    ),
    pMic = PermText(
        "Speak instead of typing", "Tap the ball of wool and say what you see, in Hindi or English.",
        "The microphone is on", "Tap the ball of wool and speak. Raat listens only after you tap.",
        "You can type instead", "Write what you see. You can turn the microphone on later in settings.",
    ),
    pNotify = PermText(
        "Let requests ring", "So your phone rings when someone nearby needs a blanket, even with the app closed.",
        "Requests will ring", "You'll hear it when someone nearby needs you.",
        "Requests won't ring", "Keep Raat open while you're on duty, or turn notifications on in settings.",
    ),
    cbAsk = "Can the volunteer call you if they can't find the person?", cbShare = "Share my number",
    cbShared = { "The volunteer who goes can call you on $it." }, cbTakeBack = "Take my number back",
    cbWho = "Only that volunteer sees it, and only until it's over.",
    cbLeft = "The person who reported left a number", whatsapp = "WhatsApp",
    firstTitle = "Help someone out in the cold",
    firstBody = "Tell Raat where they are. A volunteer nearby brings a blanket, or takes them to a shelter.",
    firstReport = "Someone needs help now", firstVolunteer = "Volunteer with Raat",
    upTitle = "New in this version", upBody = "Raat needs this before your next request.", upLater = "Later", back = "Back", notNow = "Not now",
    chOffers = "Requests for help", chUpdates = "Your report", chWatching = "Running quietly",
)

val Hindi = Strings(
    tabReport = "सूचना दें", tabVolunteer = "स्वयंसेवक", dutySeen = { "ड्यूटी के दौरान $it देख सकती है कि आप कहाँ हैं।" },
    askTitle = "कोई ठंड में\nबाहर है?",
    askBody = "जो दिख रहा है, बोलिए। हम कंबल लेकर किसी को भेजेंगे और पहुँचने पर आपको बताएँगे।",
    tapToSpeak = "दबाकर बोलिए", typeInstead = "लिखकर बताएँ",
    segReport = "सूचना", segVolunteer = "स्वयंसेवक",
    profile = "आपकी प्रोफ़ाइल", noAccount = "किसी की सूचना देने के लिए खाता नहीं चाहिए।",
    volunteerAt = { if (it.isBlank()) "रात के स्वयंसेवक" else "$it के स्वयंसेवक" }, waitingFor = { "$it की मंज़ूरी का इंतज़ार" },
    meReport = "सूचना दें", meReportSub = "ठंड में बाहर किसी के बारे में रात को बताएँ",
    meVolunteering = "स्वयंसेवा", meVolunteeringSub = "आपकी ड्यूटी और अनुरोध", meJoinSub = "कंबल लेकर पास के लोगों की मदद करें",
    close = "बंद करें",
    chatAnon = "गुमनाम, कोई नंबर नहीं दिखता", chatPhotos = "फ़ोटो जोड़ें", chatPicked = { "4 में से $it" }, chatRemove = "यह फ़ोटो हटाएँ",
    look = "रंग-रूप", lookAuto = "फ़ोन जैसा", lookLight = "हल्का", lookDark = "गहरा",
    mapHere = "मदद यहाँ आएगी", mapAsking = "स्वयंसेवकों से पूछ रहे हैं", mapComing = { "$it मिनट में मदद" }, mapThere = "मदद पहुँच गई",
    mapYou = "आप", mapArea = "इसी इलाके में", mapPerson = "वे यहाँ हैं",
    registerNgo = "संस्था चलाते हैं? वेबसाइट पर उसे जोड़ें", inNgo = "क्या आप किसी संस्था से जुड़े हैं?",
    inNgoYes = "हाँ, मेरे पास कोड है", inNgoNo = "नहीं, अपने आप", onOwn = "आप अभी से मदद शुरू कर सकते हैं।",
    understood = "रात ने क्या समझा", reading = "आपकी बात पढ़ रहे हैं", byAgent = "Amazon Bedrock पर AI एजेंट ने पढ़ा",
    byRules = "रात के नियमों ने पढ़ा", heardBy = "Amazon Transcribe ने सुना",
    deciding = { waiting, no -> "$waiting सोच रहे हैं" + if (no > 0) ", $no नहीं जा सकते" else "" }, saidYes = { "$it ने हाँ कहा" },
    typeHint = "वे कहाँ हैं और कैसे दिख रहे हैं?",
    send = "भेजें", cancel = "रद्द करें", sendNow = "रोकें और भेजें",
    listening = "सुन रहे हैं", sayThis = listOf("वे ठीक कहाँ हैं?", "कितने लोग हैं?", "जाग रहे हैं? काँप रहे हैं?"),
    locating = "आपकी जगह ढूँढ रहे हैं", locationOff = "लोकेशन बंद है", turnOn = "चालू करें",
    accurateTo = { "$it मीटर तक सही" },
    notWaking = "उठ नहीं रहे, या साँस नहीं ले रहे?", call112 = "112 पर कॉल",
    sending = "भेज रहे हैं", sendingBody = "थोड़ी देर ऐप खुला रखें।",
    failLocation = "किसी को भेजने के लिए आपकी जगह चाहिए। लोकेशन चालू करके फिर कोशिश करें।",
    failNetwork = "अभी नहीं भेजा गया। आपकी सूचना सुरक्षित है। नेटवर्क देखकर फिर कोशिश करें।",
    failLimit = "आज की सूचनाओं की सीमा पूरी हो गई। कोई ख़तरे में हो तो 112 पर कॉल करें।",
    failBusy = "अभी और सूचनाएँ नहीं ले पा रहे। कृपया 112 पर कॉल करें।",
    failMic = "आवाज़ रिकॉर्ड नहीं हुई। फिर कोशिश करें, या लिखकर बताएँ।",
    retry = "फिर कोशिश करें", micNeeded = "बोलने के लिए माइक की अनुमति दें, या लिखकर बताएँ।",
    stReceived = "सूचना मिल गई", stReceivedBody = "आपकी बात समझ रहे हैं।",
    stLooking = "स्वयंसेवक ढूँढ रहे हैं", stLookingBody = "पास में कोई न मिला तो और दूर तक देखेंगे।",
    stOffered = "पास के स्वयंसेवकों से पूछा है", stOfferedBody = "जो पहले हाँ कहेगा, वही जाएगा। एक मिनट में जवाब न मिला तो और लोगों से पूछेंगे।",
    stClaimed = { "$it आ रहे हैं" }, stClaimedBody = { "क़रीब $it मिनट में, कंबल के साथ।" },
    stClaimedSoon = "बस पहुँचने ही वाले हैं।",
    stArrived = "मदद पहुँच गई", stArrivedBody = { "$it अभी उनके साथ हैं।" },
    stResolved = "रुकने के लिए शुक्रिया",
    outcome = { o ->
        when (o) {
            "BLANKET" -> "उन्हें कंबल मिल गया है।"
            "SHELTER" -> "वे अब आश्रय में हैं।"
            "REFUSED" -> "स्वयंसेवक उनसे मिले। वे वहीं रहना चाहते हैं।"
            else -> "स्वयंसेवक ने ढूँढा, पर वे नहीं मिले। आपको दिखें तो फिर बताइए।"
        }
    },
    stUnfilled = "अभी कोई स्वयंसेवक नहीं है",
    stUnfilledBody = "आसपास सबसे पूछा, पर कोई नहीं आ सका। वे ख़तरे में हों तो 112 पर कॉल करें।",
    mergedNote = "इनके बारे में पहले ही किसी ने बताया था, इसलिए मदद का इंतज़ाम पहले से हो रहा था।",
    youSaid = "हमने यह सुना", newReport = "किसी और के बारे में बताएँ",
    keepWatching = "अब आप जा सकते हैं। हम ख़बर देंगे।",
    step = {
        when (it.code) {
            "RECEIVED" -> "सूचना मिली"
            "JOINED" -> "किसी और ने भी बताया"
            "OFFERED" -> if (it.n > 1) "${it.n} स्वयंसेवकों से एक साथ पूछा" else "स्वयंसेवक से पूछा"
            "NO_REPLY" -> "अभी जवाब नहीं, और लोगों से पूछ रहे हैं"
            "DECLINED" -> "वे नहीं जा सके, और लोगों से पूछ रहे हैं"
            "NOBODY_YET" -> "पास में कोई नहीं, और दूर देख रहे हैं"
            "ACCEPTED" -> "${it.name} तैयार हैं"
            "RELEASED", "NO_SHOW" -> "वे नहीं पहुँच सके, फिर पूछ रहे हैं"
            "ARRIVED" -> "${it.name} पहुँच गए"
            "RESOLVED" -> "काम पूरा हुआ"
            "UNFILLED" -> "कोई नहीं मिल सका"
            "AGAIN" -> "${it.name} ने स्वयंसेवकों से फिर पूछा"
            "EMERGENCY" -> "एम्बुलेंस की ज़रूरत है"
            else -> null
        }
    },
    emTitle = "अभी 112 पर\nकॉल करें", emBody = "यह मेडिकल इमरजेंसी लग रही है। पहले एम्बुलेंस बुलाइए।",
    emTell = "उन्हें यह जगह बताएँ",
    emSteps = listOf("सुरक्षित हो तो उनके पास रुकिए।", "जो भी सूखा कपड़ा हो, ओढ़ा दीजिए।",
        "पूरी तरह होश में न हों तो कुछ खिलाएँ-पिलाएँ नहीं।"),
    emVolunteer = "स्वयंसेवक को भी भेजें",
    joinTitle = "आज रात मदद करें", joinBody = "एक कंबल साथ रखें। पास में किसी को ज़रूरत होगी, तभी पूछेंगे।",
    yourName = "आपका नाम", inviteCode = "आपकी संस्था का कोड", inviteHelp = "यह अपनी संस्था के संयोजक से लें।",
    yourPhone = "आपका फ़ोन नंबर", phoneHelp = "इसे सिर्फ़ आपकी संस्था देखेगी, या संस्था न हो तो रात",
    badPhone = "नंबर जाँच लें। कम से कम 10 अंक होने चाहिए।", alreadyVolunteer = "आप पहले से किसी और संस्था के साथ जुड़े हैं।",
    removed = "आपकी संस्था ने आपको स्वयंसेवकों से हटा दिया है।", pendingTitle = { "$it की मंज़ूरी का इंतज़ार" },
    pendingBody = "वे आपकी पहचान जाँचेंगे, अक्सर फ़ोन करके। हाँ कहते ही यह स्क्रीन बदल जाएगी।",
    pendingLeave = "आप ऐप बंद करके बाद में आ सकते हैं।", otherCode = "दूसरा कोड डालें",
    blanketsYouHave = "आपके पास कंबल", join = "जुड़ें", badInvite = "कोड सही नहीं है। अपनी संस्था से पूछ लें।",
    offDuty = "आप ड्यूटी पर नहीं हैं", offDutyBody = "जब कंबल पास हो और आप जा सकें, ड्यूटी शुरू करें।",
    goOnDuty = "ड्यूटी शुरू करें", onDuty = "आप ड्यूटी पर हैं",
    onDutyBody = "पास में किसी को मदद चाहिए होगी तो फ़ोन बजेगा।", endDuty = "ड्यूटी ख़त्म करें",
    noBlankets = "ड्यूटी के लिए कम से कम एक कंबल जोड़ें।", needLocation = "ड्यूटी के लिए लोकेशन चालू करें।",
    blankets = { "$it कंबल" },
    offerTitle = "क्या आप जा सकते हैं?",
    urgency = { when (it) { "critical" -> "बहुत ज़रूरी"; "high" -> "ज़रूरी"; else -> "मदद चाहिए" } },
    away = { min, m -> (if (min == null) "" else "$min मिनट, ") + far(m, "मी", "किमी") },
    people = { if (it == 1) "1 व्यक्ति" else "$it लोग" },
    tags = mapOf(
        "awake" to "जागे हुए", "asleep" to "सो रहे हैं", "baby" to "शिशु", "child" to "बच्चा", "elderly" to "बुज़ुर्ग",
        "pregnant" to "गर्भवती", "shivering" to "काँप रहे हैं", "wet" to "गीले कपड़े", "sick" to "बीमार", "injured" to "चोट लगी है",
        "no_blanket" to "कंबल नहीं", "barefoot" to "नंगे पैर", "hungry" to "भूखे",
    ),
    unsaidPeople = "कितने लोग? बताया नहीं", unsaidAwake = "जागे हैं? बताया नहीं",
    askedTogether = { "आपके साथ पास के ${it - 1} और लोगों से पूछा गया है। जो पहले हाँ कहेगा, वही जाएगा।" },
    accept = "हाँ, मैं तैयार हूँ", decline = "नहीं जा सकते", seconds = "सेकंड", minutes = "मिनट",
    taken = "कोई और स्वयंसेवक पहले तैयार हो गए। शुक्रिया।", expired = "यह अनुरोध बंद हो चुका है।",
    chatWith = { "$it को संदेश भेजें" }, chatWithReporter = "सूचना देने वाले को संदेश भेजें", chatTitle = "गुमनाम बातचीत",
    chatNote = "कोई नंबर नहीं दिखता। संदेश और फ़ोटो एक दिन बाद मिट जाते हैं।", chatHint = "संदेश लिखें",
    chatSend = "भेजें", chatPhoto = "फ़ोटो भेजें", chatReporter = "सूचना देने वाले", chatVolunteer = "स्वयंसेवक",
    chatClosed = "यह बातचीत ख़त्म हो गई है।",
    chatStartReporter = { "$it को कुछ भी बताएँ जिससे वे उन्हें ढूँढ सकें: कोई निशान, उन्होंने क्या पहना है, जगह की फ़ोटो।" },
    chatStartVolunteer = "कुछ भी पूछें जिससे आप उन्हें ढूँढ सकें। वे जगह की फ़ोटो भेज सकते हैं।",
    chatPhotoSent = "फ़ोटो भेजी", badPhoto = "यह फ़ोटो नहीं भेजी जा सकी। कोई दूसरी आज़माएँ।",
    jobTitle = "आप रास्ते में हैं", playRecording = "सूचना सुनें", stopRecording = "रोकें",
    navigate = "Google Maps", arrived = "पहुँच गए",
    maybeDuplicate = "पास में एक और सूचना हो सकती है। आसपास भी देख लें।",
    alsoReported = { "$it लोगों ने बताया" },
    shelterHeld = "यहाँ एक जगह रोक रखी है", noShelter = "पास के आश्रय में जगह नहीं है",
    shelterFull = "भरा हुआ है",
    bedsAge = { if (it < 180) "बिस्तर ${if (it < 60) "$it मिनट" else "${it / 60} घंटे"} पहले देखे गए" else "जानकारी ${it / 60} घंटे पुरानी है। पहले फ़ोन करें।" },
    cantMakeIt = "नहीं पहुँच सकेंगे", howDidItGo = "क्या हुआ?",
    outBlanket = "कंबल दे दिया", outShelter = "आश्रय पहुँचा दिया",
    outRefused = "उन्होंने मदद नहीं ली", outNotFound = "वे नहीं मिले",
    bedsLeft = "वहाँ कितने बिस्तर बचे हैं?", done = "हो गया", skip = "पता नहीं",
    offline = "नेटवर्क नहीं है। फिर कोशिश कर रहे हैं।",
    ntWatching = "आपकी सूचना पर नज़र है", ntOnDuty = "ड्यूटी पर",
    obWelcome = "आज रात किसी को गर्माहट दें",
    obWelcomeBody = "आपके पास कोई ठंड में बाहर हो, तो रात पास के कुछ स्वयंसेवकों से पूछता है। तैयारी में दो मिनट लगते हैं।",
    obLanguage = "भाषा", obStart = "शुरू करें", obNext = "आगे", obStep = { i, n -> "चरण $i / $n" },
    travelTitle = "आप कैसे आते-जाते हैं?",
    travelBody = "ताकि सिर्फ़ उन्हीं के लिए पूछें जिन तक आप समय पर पहुँच सकें, और उन्हें बता सकें कि कितनी देर लगेगी।",
    travelModes = mapOf("foot" to "पैदल", "cycle" to "साइकिल", "bike" to "स्कूटर या बाइक", "car" to "कार"),
    travelReach = { when (it) { "foot" -> "2 किमी तक के लोगों के लिए पूछेंगे"; "cycle" -> "5 किमी तक के लोगों के लिए पूछेंगे"; else -> "15 किमी तक के लोगों के लिए पूछेंगे" } },
    permsTitle = "दो अनुमतियाँ", permsBody = "ताकि अनुरोध आप तक पहुँच सके।",
    permLocation = "लोकेशन", permLocationWhy = "सिर्फ़ ड्यूटी के दौरान, यह देखने के लिए कि सबसे पास कौन है।",
    permNotify = "सूचनाएँ", permNotifyWhy = "ताकि पास में किसी को कंबल चाहिए हो तो फ़ोन बजे, ऐप बंद होने पर भी।",
    permAllow = "अनुमति दें", permOn = "मिल गई",
    howTitle = "अनुरोध कैसे आता है",
    howSteps = listOf("उस व्यक्ति के पास के तीन तक स्वयंसेवकों से एक साथ पूछा जाता है।",
        "जो पहले हाँ कहे, वही जाता है। बाकियों को बता देते हैं कि कोई रास्ते में है।",
        "मना करना ठीक है। हम अगले व्यक्ति से पूछ लेते हैं।",
        "अगर कोई जाग नहीं रहा या साँस नहीं ले रहा, तो पहले 112 पर कॉल करें।"),
    obFinish = "मैं तैयार हूँ",
    choiceTitle = "आप क्या करना चाहते हैं?", tryAgain = "फिर से कोशिश करें",
    pLocation = PermText(
        "आप कहाँ हैं?", "रात मदद वहीं भेजता है जहाँ आप हैं। इसका इस्तेमाल सिर्फ़ सूचना देते समय या ड्यूटी के दौरान होता है।",
        "लोकेशन चालू है", "मदद वहीं पहुँचेगी जहाँ आप हैं।",
        "लोकेशन नहीं मिली", "कोई बात नहीं। सूचना देते समय लिख दें कि व्यक्ति कहाँ है।",
    ),
    pLocationDuty = PermText(
        "ड्यूटी पर आप कहाँ हैं?", "सिर्फ़ ड्यूटी के दौरान, यह देखने के लिए कि सबसे पास कौन है।",
        "लोकेशन चालू है", "पास में किसी को मदद चाहिए होगी तो रात आपसे पूछ सकेगा।",
        "लोकेशन नहीं मिली", "इसके बिना रात आपसे नहीं पूछ सकता। ड्यूटी शुरू करने से पहले सेटिंग में चालू कर लें।",
    ),
    pMic = PermText(
        "लिखने के बजाय बोलें", "ऊन के गोले को छुएँ और जो दिख रहा है बताएँ, हिंदी या अंग्रेज़ी में।",
        "माइक चालू है", "ऊन के गोले को छुएँ और बोलें। रात तभी सुनता है जब आप छूते हैं।",
        "आप लिख भी सकते हैं", "जो दिख रहा है लिख दें। माइक बाद में सेटिंग में चालू कर सकते हैं।",
    ),
    pNotify = PermText(
        "अनुरोध पर फ़ोन बजे", "ताकि पास में किसी को कंबल चाहिए हो तो फ़ोन बजे, ऐप बंद होने पर भी।",
        "अनुरोध पर फ़ोन बजेगा", "पास में किसी को आपकी ज़रूरत होगी तो आपको पता चलेगा।",
        "अनुरोध पर फ़ोन नहीं बजेगा", "ड्यूटी के दौरान रात खुला रखें, या सेटिंग में सूचनाएँ चालू करें।",
    ),
    cbAsk = "अगर स्वयंसेवक उस व्यक्ति को न ढूँढ पाए, तो क्या वे आपको फ़ोन कर सकते हैं?", cbShare = "मेरा नंबर दें",
    cbShared = { "जो स्वयंसेवक जाएगा, वह आपको $it पर फ़ोन कर सकता है।" }, cbTakeBack = "मेरा नंबर हटाएँ",
    cbWho = "सिर्फ़ वही स्वयंसेवक देखेगा, और सिर्फ़ काम पूरा होने तक।",
    cbLeft = "सूचना देने वाले ने नंबर दिया है", whatsapp = "WhatsApp",
    firstTitle = "ठंड में बाहर किसी की मदद करें",
    firstBody = "बताइए वे कहाँ हैं। पास का कोई स्वयंसेवक कंबल लाएगा, या उन्हें आश्रय तक ले जाएगा।",
    firstReport = "किसी को अभी मदद चाहिए", firstVolunteer = "रात के स्वयंसेवक बनें",
    upTitle = "इस नए वर्ज़न में", upBody = "अगले अनुरोध से पहले रात को यह चाहिए।", upLater = "बाद में", back = "पीछे", notNow = "अभी नहीं",
    chOffers = "मदद के अनुरोध", chUpdates = "आपकी सूचना", chWatching = "चुपचाप चल रहा है",
)

fun stringsFor(lang: Lang) = if (lang == Lang.HI) Hindi else English

val LocalStrings = staticCompositionLocalOf { English }
val LocalLang = staticCompositionLocalOf { Lang.EN }
