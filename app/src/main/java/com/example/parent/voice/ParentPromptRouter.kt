package com.example.parent.voice

import com.example.parent.ui.components.ParentSupportChatbotEngine

internal enum class ParentIntent { TUTOR, FEES, ATTENDANCE, RESULT, GATE, POLICY, FAQ, SUMMARY }

internal object ParentPromptRouter {
    val tutor = VoicePhrase("Study hints|पढ़ाई के संकेत|अभ्यासाचे संकेत|અભ્યાસના સંકેત|পড়ার ইঙ্গিত|படிப்பு குறிப்புகள்|చదువు సూచనలు|ಅಭ್ಯಾಸದ ಸುಳಿವು|പഠന സൂചനകൾ|ਪੜ੍ਹਾਈ ਦੇ ਸੰਕੇਤ|ପାଠ ସଙ୍କେତ|অধ্যয়নৰ ইংগিত|پڑھائی کے اشارے")
    private val gate = VoicePhrase("Open Gate Pass. Share the exit OTP only with authorised gate staff.|गेट पास खोलें। निकास OTP सिर्फ़ अधिकृत गार्ड को दिखाएँ।|गेट पास उघडा. OTP फक्त अधिकृत रक्षकाला दाखवा.|ગેટ પાસ ખોલો. OTP ફક્ત અધિકૃત રક્ષકને બતાવો.|গেট পাস খুলুন। শুধু অনুমোদিত রক্ষীকে OTP দেখান।|கேட் பாஸைத் திறக்கவும். அங்கீகரிக்கப்பட்ட காவலரிடம் மட்டும் OTP காட்டவும்.|గేట్ పాస్ తెరవండి. అనుమతి ఉన్న గార్డుకే OTP చూపండి.|ಗೇಟ್ ಪಾಸ್ ತೆರೆಯಿರಿ. ಅಧಿಕೃತ ಸಿಬ್ಬಂದಿಗೆ ಮಾತ್ರ OTP ತೋರಿಸಿ.|ഗേറ്റ് പാസ് തുറക്കുക. അംഗീകൃത ജീവനക്കാരെ മാത്രം OTP കാണിക്കുക.|ਗੇਟ ਪਾਸ ਖੋਲ੍ਹੋ। OTP ਸਿਰਫ਼ ਅਧਿਕਾਰਤ ਗਾਰਡ ਨੂੰ ਦਿਖਾਓ।|ଗେଟ୍ ପାସ୍ ଖୋଲନ୍ତୁ। କେବଳ ଅଧିକୃତ କର୍ମୀଙ୍କୁ OTP ଦେଖାନ୍ତୁ।|গেট পাছ খোলক। কেৱল অনুমোদিত ৰক্ষীক OTP দেখুৱাওক।|گیٹ پاس کھولیں۔ صرف مجاز گارڈ کو OTP دکھائیں۔")
    private val policy = VoicePhrase("Check school notices or ask the school office for the current policy.|ताज़ा नियम के लिए स्कूल की सूचनाएँ देखें या कार्यालय से पूछें।|शाळेच्या सूचना पाहा किंवा कार्यालयात विचारा.|શાળાની સૂચનાઓ જુઓ અથવા કચેરીને પૂછો.|স্কুলের নোটিশ দেখুন বা অফিসে জিজ্ঞাসা করুন।|பள்ளி அறிவிப்பைப் பார்க்கவும் அல்லது அலுவலகத்தில் கேட்கவும்.|పాఠశాల నోటీసులు చూడండి లేదా కార్యాలయంలో అడగండి.|ಶಾಲೆಯ ಸೂಚನೆ ನೋಡಿ ಅಥವಾ ಕಚೇರಿಯಲ್ಲಿ ಕೇಳಿ.|സ്കൂൾ അറിയിപ്പുകൾ നോക്കുക അല്ലെങ്കിൽ ഓഫീസിൽ ചോദിക്കുക.|ਸਕੂਲ ਦੇ ਨੋਟਿਸ ਵੇਖੋ ਜਾਂ ਦਫ਼ਤਰ ਤੋਂ ਪੁੱਛੋ।|ସ୍କୁଲ ନୋଟିସ ଦେଖନ୍ତୁ ବା ଅଫିସରେ ପଚାରନ୍ତୁ।|বিদ্যালয়ৰ জাননী চাওক বা কাৰ্যালয়ত সোধক।|اسکول کا نوٹس دیکھیں یا دفتر سے پوچھیں۔")
    private val step = VoicePhrase("What is known? Write the first step. How can you check it?|क्या दिया है? पहला कदम लिखो। उसे कैसे जाँचोगे?|काय दिले आहे? पहिली पायरी लिहा. तपासणार कसे?|શું આપ્યું છે? પહેલું પગલું લખો. કેવી રીતે ચકાસશો?|কী দেওয়া আছে? প্রথম ধাপ লেখো। কীভাবে যাচাই করবে?|என்ன தரப்பட்டுள்ளது? முதல் படியை எழுது. எப்படி சரிபார்ப்பாய்?|ఏమి ఇచ్చారు? మొదటి దశ రాయి. ఎలా తనిఖీ చేస్తావు?|ಏನು ನೀಡಲಾಗಿದೆ? ಮೊದಲ ಹಂತ ಬರೆ. ಹೇಗೆ ಪರಿಶೀಲಿಸುವೆ?|എന്താണ് തന്നത്? ആദ്യപടി എഴുതൂ. എങ്ങനെ പരിശോധിക്കും?|ਕੀ ਦਿੱਤਾ ਹੈ? ਪਹਿਲਾ ਕਦਮ ਲਿਖੋ। ਕਿਵੇਂ ਜਾਂਚੋਗੇ?|କଣ ଦିଆଯାଇଛି? ପ୍ରଥମ ପଦ ଲେଖ। କେମିତି ଯାଞ୍ଚ କରିବ?|কি দিয়া আছে? প্ৰথম ধাপ লিখা। কেনেকৈ পৰীক্ষা কৰিবা?|کیا دیا گیا ہے؟ پہلا قدم لکھو۔ کیسے جانچو گے؟")
    private val practice = VoicePhrase("Practice|अभ्यास|सराव|અભ્યાસ|অনুশীলন|பயிற்சி|అభ్యాసం|ಅಭ್ಯಾಸ|പരിശീലനം|ਅਭਿਆਸ|ଅଭ୍ୟାସ|অনুশীলন|مشق")
    private val reason = VoicePhrase("Give an example. What changes if one condition changes?|एक उदाहरण दो। एक शर्त बदलने से क्या बदलेगा?|उदाहरण द्या. एक अट बदलली तर काय होईल?|ઉદાહરણ આપો. એક શરત બદલાય તો શું થાય?|উদাহরণ দাও। একটি শর্ত বদলালে কী হবে?|உதாரணம் கொடு. ஒரு நிபந்தனை மாறினால் என்ன ஆகும்?|ఉదాహరణ ఇవ్వు. ఒక షరతు మారితే ఏమవుతుంది?|ಉದಾಹರಣೆ ಕೊಡು. ಒಂದು ಷರತ್ತು ಬದಲಾದರೆ ಏನಾಗುತ್ತದೆ?|ഉദാഹരണം നൽകൂ. ഒരു വ്യവസ്ഥ മാറ്റിയാൽ എന്താകും?|ਮਿਸਾਲ ਦਿਓ। ਇੱਕ ਸ਼ਰਤ ਬਦਲਣ ਨਾਲ ਕੀ ਹੋਵੇਗਾ?|ଉଦାହରଣ ଦିଅ। ଗୋଟିଏ ସର୍ତ୍ତ ବଦଳିଲେ କଣ ହେବ?|উদাহৰণ দিয়া। এটা চৰ্ত সলনি হ’লে কি হ’ব?|مثال دو۔ ایک شرط بدلنے سے کیا ہوگا؟")
    private val arithmetic = Regex("""(\d{1,5})\s*([+−×÷*/-])\s*(\d{1,5})""")

    fun classify(text: String, study: Boolean = false): ParentIntent {
        val q = text.lowercase().trim()
        fun has(words: String) = words.split('|').any { it in q }
        return when {
            has("otp|gate pass|गेट पास|ओटीपी|গেট পাস|گیٹ پاس") -> ParentIntent.GATE
            study -> ParentIntent.TUTOR
            has("policy|policies|school rules|नीति|नियम|নিয়ম|નિયમ|قواعد") -> ParentIntent.POLICY
            has("report card|results|marksheet|रिपोर्ट|नतीजे|परिणाम|ফলাফল|પરિણામ|முடிவுகள்|ఫలితాలు|ಫಲಿತಾಂಶ|ഫലം|ਨਤੀਜਾ|ଫଳାଫଳ|ফলাফল|نتائج") -> ParentIntent.RESULT
            has("attendance|हाज़िरी|हाजिरी|हजेरी|उपस्थिति|હાજરી|উপস্থিতি|வருகை|హాజరు|ಹಾಜರಿ|ഹാജർ|ਹਾਜ਼ਰੀ|ଉପସ୍ଥାନ|উপস্থিতি|حاضری") -> ParentIntent.ATTENDANCE
            has("fee|upi|dues|फ़ीस|फीस|शुल्क|ફી|ফি|கட்டணம்|ఫీజు|ಶುಲ್ಕ|ഫീസ്|ਫੀਸ|ଫିସ୍|মাচুল|فیس") -> ParentIntent.FEES
            arithmetic.containsMatchIn(q) || has("solve|reason|explain|why |math|calculate|sequence|study|समझा|क्यों|हल कर|गणित|তর্ক|কেন|શા માટે|ஏன்|ఎందుకు|ಏಕೆ|എന്ത്|ਕਿਉਂ|କାହିଁକି|কিয়|کیوں") -> ParentIntent.TUTOR
            ParentSupportChatbotEngine.faqs.any { f -> f.keywords.any { q.contains(it, ignoreCase = true) } } -> ParentIntent.FAQ
            else -> ParentIntent.SUMMARY
        }
    }

    fun hint(question: String, code: String): String {
        val match = arithmetic.find(question)
        val task = if (match == null) reason(code) else {
            val (x, op, y) = match.destructured
            val b = y.toInt()
            val a = x.toInt()
            val example = when (op) {
                "+", "-", "−" -> "$x $op ($b) → ($x $op " + (b / 2) + ") $op " + (b - b / 2)
                "*", "×" -> "$x × $y → ($x × " + (b / 2) + ") + ($x × " + (b - b / 2) + ")"
                else -> "$x ÷ $y → $y × ? = $x"
            }
            return "1. " + step(code) + "\n2. " + example + "\n" + practice(code) + " · " + (a + 1) + " $op $y = ?"
        }
        return "1. " + step(code) + "\n2. " + practice(code) + " · " + task
    }

    fun answer(query: String, study: Boolean, code: String, hi: Boolean, feePolicy: String, summary: () -> String): String {
        val intent = classify(query, study)
        fun feeFaq() = ParentSupportChatbotEngine.answer(
            ParentSupportChatbotEngine.faqs.first { it.id == "fees_results" }, code, hi
        )
        return when (intent) {
            ParentIntent.GATE -> gate(code)
            ParentIntent.TUTOR -> hint(query, code)
            ParentIntent.POLICY -> if (classify(query.replace(Regex("(?i)policy|policies|नीति|नियम"), "")) == ParentIntent.FEES)
                feePolicy.ifBlank { policy(code) } else policy(code)
            ParentIntent.RESULT -> feeFaq()
            ParentIntent.ATTENDANCE, ParentIntent.FEES -> summary() + "\n" + feeFaq()
            ParentIntent.FAQ -> ParentSupportChatbotEngine.reply(query, code, hi)
            ParentIntent.SUMMARY -> summary()
        }
    }
}
