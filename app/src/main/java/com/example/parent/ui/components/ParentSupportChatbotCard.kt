package com.example.parent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.model.ParentRegionalLanguageRegistry
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.theme.LocalParentPatternArchSpec
import com.example.parent.ui.theme.LocalParentPatternPalette
import com.example.parent.ui.theme.parentShapeFor

data class ParentSupportFaqItem(
    val id: String,
    val keywords: List<String>,
    val questionByLang: Map<String, String>,
    val answerByLang: Map<String, String>,
)

data class ParentSupportChatMsg(
    val id: Int,
    val isUser: Boolean,
    val text: String,
)

object ParentSupportChatbotEngine {

    private fun pick(map: Map<String, String>, langCode: String, isHindi: Boolean): String {
        val code = ParentRegionalLanguageRegistry.normalizeCode(langCode)
        if (code == "en" && isHindi) return map["hi"] ?: map["en"].orEmpty()
        return map[code] ?: map["en"].orEmpty()
    }

    val faqs: List<ParentSupportFaqItem> = listOf(
        ParentSupportFaqItem(
            id = "link_child",
            keywords = listOf("link", "code", "child", "add", "school", "लिंक", "कोड", "बच्चा", "जोड़", "स्कूल", "লিঙ্ক", "இணை", "లింక్", "ಲಿಂಕ್", "ലിങ്ക്", "ਲਿੰਕ", "ଲିଙ୍କ୍", "লিংক", "لنک"),
            questionByLang = mapOf(
                "en" to "How to link my child?",
                "hi" to "बच्चे को कैसे जोड़ें?",
                "mr" to "मुलाला कसे लिंक करावे?",
                "gu" to "બાળકને કેવી રીતે લિંક કરવું?",
                "bn" to "সন্তানকে কীভাবে লিঙ্ক করব?",
                "ta" to "குழந்தையை எப்படி இணைப்பது?",
                "te" to "పిల్లలను ఎలా లింక్ చేయాలి?",
                "kn" to "ಮಗುವನ್ನು ಹೇಗೆ ಲಿಂಕ್ ಮಾಡಬೇಕು?",
                "ml" to "കുട്ടിയെ എങ്ങനെ ലിങ്ക് ചെയ്യാം?",
                "pa" to "ਬੱਚੇ ਨੂੰ ਕਿਵੇਂ ਲਿੰਕ ਕਰੀਏ?",
                "or" to "ପିଲାଙ୍କୁ କିପରି ଲିଙ୍କ୍ କରିବେ?",
                "as" to "সন্তানক কেনেকৈ লিংক কৰিব?",
                "ur" to "بچے کو کیسے لنک کریں؟",
            ),
            answerByLang = mapOf(
                "en" to "Ask your school office for the school code and one-time child code, then tap Add Child in Profile & Settings. A combined orgId~CODE token links immediately.",
                "hi" to "स्कूल कार्यालय से स्कूल कोड व बच्चे का वन-टाइम कोड लें, फिर प्रोफ़ाइल व सेटिंग्स में बच्चा जोड़ें पर टैप करें। पूरा कोड डालते ही बच्चा तुरंत जुड़ जाएगा।",
                "mr" to "शाळेकडून स्कूल कोड व वन-टाइम चाइल्ड कोड घ्या आणि प्रोफाइलमधील मूल जोडा वर टॅप करा.",
                "gu" to "શાળામાંથી સ્કૂલ કોડ અને વન-ટાઇમ ચાઇલ્ડ કોડ લો, પછી પ્રોફાઇલમાં બાળક ઉમેરો પર ટૅપ કરો.",
                "bn" to "স্কুল অফিস থেকে স্কুল কোড ও ওয়ান-টাইম কোড নিয়ে প্রোফাইল থেকে সন্তান যোগ করুন।",
                "ta" to "பள்ளி அலுவலகத்திலிருந்து குறியீட்டைப் பெற்று சுயவிவரத்தில் குழந்தையைச் சேர் என்பதைத் தட்டவும்.",
                "te" to "పాఠశాల నుండి కోడ్ తీసుకుని ప్రొఫైల్‌లో పిల్లలను జోడించు నొక్కండి.",
                "kn" to "ಶಾಲೆಯಿಂದ ಕೋಡ್ ಪಡೆದು ಪ್ರೊಫೈಲ್‌ನಲ್ಲಿ ಮಗುವನ್ನು ಸೇರಿಸಿ ಟ್ಯಾಪ್ ಮಾಡಿ.",
                "ml" to "സ്കൂളിൽ നിന്ന് കോഡ് വാങ്ങി പ്രൊഫൈലിൽ കുട്ടിയെ ചേർക്കുക അമർത്തുക.",
                "pa" to "ਸਕੂਲ ਤੋਂ ਕੋਡ ਲੈ ਕੇ ਪ੍ਰੋਫਾਈਲ ਵਿੱਚ ਬੱਚਾ ਜੋੜੋ 'ਤੇ ਟੈਪ ਕਰੋ।",
                "or" to "ସ୍କୁଲରୁ କୋଡ୍ ଆଣି ପ୍ରୋଫାଇଲରେ ପିଲା ଯୋଡ଼ନ୍ତୁ ଟ୍ୟାପ୍ କରନ୍ତୁ।",
                "as" to "বিদ্যালয়ৰ পৰা ক'ড লৈ প্ৰফাইলত সন্তান যোগ কৰক টেপ কৰক।",
                "ur" to "اسکول سے کوڈ حاصل کر کے پروفائل میں بچہ شامل کریں پر ٹیپ کریں۔",
            ),
        ),
        ParentSupportFaqItem(
            id = "fees_results",
            keywords = listOf("fee", "result", "marks", "report", "upi", "attendance", "फ़ीस", "नतीजे", "हाज़िरी", "रिपोर्ट", "ফি", "கட்டணம்", "ఫీజు", "ಶುಲ್ಕ", "ഫീസ്", "ਫੀਸ", "ଫି", "ফীচ", "فیس"),
            questionByLang = mapOf(
                "en" to "Where are fees, results & attendance?",
                "hi" to "फ़ीस, नतीजे और हाज़िरी कहाँ दिखेंगे?",
                "mr" to "फी, निकाल आणि हजेरी कुठे दिसेल?",
                "gu" to "ફી, પરિણામ અને હાજરી ક્યાં દેખાશે?",
                "bn" to "ফি, ফলাফল ও হাজিরা কোথায় দেখব?",
                "ta" to "கட்டணம், முடிவுகள் & வருகை எங்கே?",
                "te" to "ఫీజు, ఫలితాలు & హాజరు ఎక్కడ?",
                "kn" to "ಶುಲ್ಕ, ಫಲಿತಾಂಶ ಮತ್ತು ಹಾಜರಾತಿ ಎಲ್ಲಿ?",
                "ml" to "ഫീസ്, ഫലം, ഹാജർ എവിടെ കാണാം?",
                "pa" to "ਫੀਸ, ਨਤੀਜੇ ਅਤੇ ਹਾਜ਼ਰੀ ਕਿੱਥੇ ਦਿਸਣਗੇ?",
                "or" to "ଫି, ଫଳାଫଳ ଓ ଉପସ୍ଥାନ କେଉଁଠି?",
                "as" to "ফীচ, ফলাফল আৰু উপস্থিতি ক'ত দেখিব?",
                "ur" to "فیس، نتائج اور حاضری کہاں نظر آئے گی؟",
            ),
            answerByLang = mapOf(
                "en" to "Use the bottom tabs for Home, Attendance, Fees, Results, and Notices. When the school publishes an update, it appears here automatically even offline from cache.",
                "hi" to "नीचे दिए टैब से होम, हाज़िरी, फ़ीस, नतीजे और सूचनाएँ देखें। स्कूल अपडेट होते ही डेटा अपने आप दिखता है और ऑफ़लाइन में भी सहेजा रहता है।",
                "mr" to "खालच्या टॅबमधून होम, हजेरी, फी, निकाल आणि सूचना पहा. डेटा ऑफलाइनमध्येही उपलब्ध राहतो.",
                "gu" to "નીચેના ટેબથી હોમ, હાજરી, ફી, પરિણામ અને સૂચનાઓ જુઓ. ઓફલાઇનમાં પણ ડેટા દેખાય છે.",
                "bn" to "নিচের ট্যাব থেকে হোম, হাজিরা, ফি, ফলাফল ও নোটিশ দেখুন। অফলাইনেও ক্যাশ থেকে দেখা যায়।",
                "ta" to "கீழே உள்ள தாவல்களில் முகப்பு, வருகை, கட்டணம், முடிவுகள் & அறிவிப்புகளைப் பார்க்கலாம்.",
                "te" to "కింది ట్యాబ్‌లలో హోమ్, హాజరు, ఫీజు, ఫలితాలు మరియు నోటీసులు చూడండి.",
                "kn" to "ಕೆಳಗಿನ ಟ್ಯಾಬ್‌ಗಳಲ್ಲಿ ಹೋಮ್, ಹಾಜರಾತಿ, ಶುಲ್ಕ, ಫಲಿತಾಂಶ ಮತ್ತು ಸೂಚನೆಗಳನ್ನು ನೋಡಿ.",
                "ml" to "താഴത്തെ ടാബുകളിൽ ഹോം, ഹാജർ, ഫീസ്, ഫലം, അറിയിപ്പുകൾ കാണാം.",
                "pa" to "ਹੇਠਾਂ ਟੈਬਾਂ ਤੋਂ ਹੋਮ, ਹਾਜ਼ਰੀ, ਫੀਸ, ਨਤੀਜੇ ਅਤੇ ਸੂਚਨਾਵਾਂ ਵੇਖੋ।",
                "or" to "ତଳ ଟ୍ୟାବ୍‌ରୁ ହୋମ୍, ଉପସ୍ଥାନ, ଫି, ଫଳାଫଳ ଓ ନୋଟିସ୍ ଦେଖନ୍ତୁ।",
                "as" to "তলৰ টেবৰ পৰা হোম, উপস্থিতি, ফীচ, ফলাফল আৰু জাননী চাওক।",
                "ur" to "نیچے موجود ٹیبز سے ہوم، حاضری، فیس، نتائج اور نوٹسز دیکھیں۔",
            ),
        ),
        ParentSupportFaqItem(
            id = "bus_tracking",
            keywords = listOf("bus", "gps", "track", "stop", "driver", "बस", "रूट", "ट्रैक", "বাস", "பேருந்து", "బస్సు", "ಬಸ್", "ബസ്", "ਬੱਸ", "ବସ୍", "বাছ", "بس"),
            questionByLang = mapOf(
                "en" to "How does school bus status work?",
                "hi" to "स्कूल बस स्थिति कैसे देखें?",
                "mr" to "स्कूल बस स्थिती कशी पहावी?",
                "gu" to "સ્કૂલ બસની સ્થિતિ કેવી રીતે જોવી?",
                "bn" to "স্কুল বাসের অবস্থা কীভাবে দেখব?",
                "ta" to "பள்ளி பேருந்து நிலையை எவ்வாறு பார்ப்பது?",
                "te" to "స్కూల్ బస్సు స్థితి ఎలా చూడాలి?",
                "kn" to "ಶಾಲಾ ಬಸ್ ಸ್ಥಿತಿಯನ್ನು ಹೇಗೆ ನೋಡುವುದು?",
                "ml" to "സ്കൂൾ ബസ് നില എങ്ങനെ കാണാം?",
                "pa" to "ਸਕੂਲ ਬੱਸ ਦੀ ਸਥਿਤੀ ਕਿਵੇਂ ਵੇਖੀਏ?",
                "or" to "ସ୍କୁଲ ବସ୍ ସ୍ଥିତି କିପରି ଦେଖିବେ?",
                "as" to "স্কুল বাছৰ অৱস্থা কেনেকৈ চাব?",
                "ur" to "اسکول بس کی حالت کیسے دیکھیں؟",
            ),
            answerByLang = mapOf(
                "en" to "Open the Bus card on Home to view boarding status and driver updates. Live GPS shows when the school enables it; manual boarding updates appear otherwise.",
                "hi" to "होम स्क्रीन पर बस कार्ड खोलकर बोर्डिंग स्थिति और ड्राइवर अपडेट देखें। स्कूल द्वारा चालू करने पर लाइव GPS दिखेगा, वरना मैनुअल ट्रिप स्थिति दिखेगी।",
                "mr" to "होमवरील बस कार्ड उघडून बोर्डिंग स्थिती व ड्रायव्हर अपडेट पहा.",
                "gu" to "હોમ પર બસ કાર્ડ ખોલીને બોર્ડિંગ સ્થિતિ અને ડ્રાઇવર અપડેટ જુઓ.",
                "bn" to "হোম থেকে বাস কার্ড খুলে বোর্ডিং অবস্থা ও লাইভ আপডেট দেখুন।",
                "ta" to "முகப்பில் பேருந்து அட்டையைத் திறந்து பயண நிலையைப் பார்க்கவும்.",
                "te" to "హోమ్‌లోని బస్సు కార్డ్ తెరిచి బోర్డింగ్ స్థితిని చూడండి.",
                "kn" to "ಹೋಮ್‌ನಲ್ಲಿರುವ ಬಸ್ ಕಾರ್ಡ್ ತೆರೆದು ಬೋರ್ಡಿಂಗ್ ಸ್ಥಿತಿ ನೋಡಿ.",
                "ml" to "ഹോമിലെ ബസ് കാർഡ് തുറന്ന് ബോർഡിംഗ് നില കാണാം.",
                "pa" to "ਹੋਮ 'ਤੇ ਬੱਸ ਕਾਰਡ ਖੋਲ੍ਹ ਕੇ ਬੋਰਡਿੰਗ ਸਥਿਤੀ ਵੇਖੋ।",
                "or" to "ହୋମ୍‌ରେ ବସ୍ କାର୍ଡ ଖୋଲି ବୋର୍ଡିଂ ସ୍ଥିତି ଦେଖନ୍ତୁ।",
                "as" to "হোমত বাছ কাৰ্ড খুলি বৰ্ডিং অৱস্থা চাওক।",
                "ur" to "ہوم پر بس کارڈ کھول کر بورڈنگ کی حالت اور ڈرائیور اپ ڈیٹ دیکھیں۔",
            ),
        ),
        ParentSupportFaqItem(
            id = "theme_lang",
            keywords = listOf("theme", "language", "dark", "light", "urdu", "rtl", "थीम", "भाषा", "डार्क", "लाइट", "ভাষা", "மொழி", "భాష", "ಭಾಷೆ", "ഭാഷ", "ਭਾਸ਼ਾ", "ଭାଷା", "زبان"),
            questionByLang = mapOf(
                "en" to "Change language or 5 UI themes?",
                "hi" to "भाषा या 5 UI थीम कैसे बदलें?",
                "mr" to "भाषा किंवा 5 थीम कशा बदलायच्या?",
                "gu" to "ભાષા કે 5 થીમ કેવી રીતે બદલવી?",
                "bn" to "ভাষা বা ৫টি থিম কীভাবে বদলাব?",
                "ta" to "மொழி அல்லது 5 தீம்களை மாற்றுவது எப்படி?",
                "te" to "భాష లేదా 5 థీమ్‌లు ఎలా మార్చాలి?",
                "kn" to "ಭಾಷೆ ಅಥವಾ 5 ಥೀಮ್ ಬದಲಿಸುವುದು ಹೇಗೆ?",
                "ml" to "ഭാഷയോ 5 തീമുകളോ എങ്ങനെ മാറ്റാം?",
                "pa" to "ਭਾਸ਼ਾ ਜਾਂ 5 ਥੀਮ ਕਿਵੇਂ ਬਦਲੀਏ?",
                "or" to "ଭାଷା ବା 5 ଥିମ୍ କିପରି ବଦଳାଇବେ?",
                "as" to "ভাষা বা ৫টা থীম কেনেকৈ সলাব?",
                "ur" to "زبان یا 5 تھیمز کیسے بدلیں؟",
            ),
            answerByLang = mapOf(
                "en" to "Right here in Profile & Settings, tap any of the 13 languages (Urdu switches to RTL automatically) and pick Light/Dark plus any of the 5 flagship UI themes.",
                "hi" to "इसी प्रोफ़ाइल व सेटिंग्स पेज में 13 भारतीय भाषाएँ (उर्दू RTL सहित) चुनें और लाइट/डार्क के साथ 5 मुख्य UI थीम में से चुनें।",
                "mr" to "याच सेटिंग्स पेजमध्ये 13 भाषा (उर्दू RTL सह), लाइट/डार्क आणि 5 मुख्य थीम निवडा.",
                "gu" to "આ જ સેટિંગ્સ પેજમાં 13 ભાષાઓ (ઉર્દૂ RTL સાથે), લાઇટ/ડાર્ક અને 5 મુખ્ય થીમ પસંદ કરો.",
                "bn" to "এই সেটিংস পেজেই ১৩টি ভাষা (উর্দু RTL সহ), লাইট/ডার্ক ও ৫টি প্রধান থিম বাছুন।",
                "ta" to "இந்த அமைப்புகள் பக்கத்தில் 13 மொழிகள் (உருது RTL உட்பட), ஒளி/இருள் மற்றும் 5 தீம்களை மாற்றலாம்.",
                "te" to "ఈ సెట్టింగ్స్ పేజీలో 13 భాషలు (ఉర్దూ RTL తో), లైట్/డార్క్ & 5 థీమ్‌లను ఎంచుకోండి.",
                "kn" to "ಈ ಸೆಟ್ಟಿಂಗ್ಸ್ ಪುಟದಲ್ಲೇ 13 ಭಾಷೆಗಳು (ಉರ್ದು RTL ಸಹಿತ), ಲೈಟ್/ಡಾರ್ಕ್ ಮತ್ತು 5 ಥೀಮ್ ಆಯ್ಕೆ ಮಾಡಿ.",
                "ml" to "ഈ ക്രമീകരണ പേജിൽ 13 ഭാഷകളും (ഉർദു RTL ഉൾപ്പെടെ) 5 തീമുകളും ലൈറ്റ്/ഡാർക്കും മാറ്റാം.",
                "pa" to "ਇਸੇ ਸੈਟਿੰਗਾਂ ਪੰਨੇ ਵਿੱਚ 13 ਭਾਸ਼ਾਵਾਂ (ਉਰਦੂ RTL ਸਮੇਤ), ਲਾਈਟ/ਡਾਰਕ ਅਤੇ 5 ਥੀਮ ਚੁਣੋ।",
                "or" to "ଏହି ସେଟିଙ୍ଗସ୍ ପୃଷ୍ଠାରେ 13ଟି ଭାଷା (ଉର୍ଦ୍ଦୁ RTL ସହିତ), ଲାଇଟ୍/ଡାର୍କ୍ ଓ 5ଟି ଥିମ୍ ବାଛନ୍ତୁ।",
                "as" to "এই ছেটিংছ পৃষ্ঠাতেই ১৩টা ভাষা (উৰ্দু RTL সহ), লাইট/ডাৰ্ক আৰু ৫টা থীম বাছক।",
                "ur" to "اسی پروفائل اور سیٹنگز صفحے میں 13 زبانیں (اردو RTL کے ساتھ) اور 5 تھیمز چنیں۔",
            ),
        ),
        ParentSupportFaqItem(
            id = "privacy",
            keywords = listOf("privacy", "lock", "delete", "account", "सुरक्षा", "लॉक", "हटाएँ", "गोपनीयता", "গোপনীয়তা", "பாதுகாப்பு", "భద్రత", "ಭದ್ರತೆ", "സുരക്ഷ", "ਸੁਰੱਖਿਆ", "ସୁରକ୍ଷା", "সুৰক্ষা", "حفاظت"),
            questionByLang = mapOf(
                "en" to "App Lock & deleting my account?",
                "hi" to "ऐप लॉक व खाता हटाना?",
                "mr" to "अ‍ॅप लॉक आणि खाते हटवणे?",
                "gu" to "એપ લોક અને એકાઉન્ટ ડિલીટ?",
                "bn" to "অ্যাপ লক ও অ্যাকাউন্ট মোছা?",
                "ta" to "ஆப் லாக் & கணக்கு நீக்கம்?",
                "te" to "యాప్ లాక్ & ఖాతా తొలగింపు?",
                "kn" to "ಆ್ಯಪ್ ಲಾಕ್ & ಖಾತೆ ಅಳಿಸುವಿಕೆ?",
                "ml" to "ആപ്പ് ലോക്കും അക്കൗണ്ട് നീക്കലും?",
                "pa" to "ਐਪ ਲਾਕ ਅਤੇ ਖਾਤਾ ਮਿਟਾਉਣਾ?",
                "or" to "ଆପ୍ ଲକ୍ ଓ ଖାତା ଡିଲିଟ୍?",
                "as" to "এপ লক আৰু একাউণ্ট ডিলিট?",
                "ur" to "ایپ لاک اور اکاؤنٹ حذف کرنا؟",
            ),
            answerByLang = mapOf(
                "en" to "Turn on App Lock in Security above to protect records with fingerprint or PIN. Account deletion is available under the Data section below.",
                "hi" to "बच्चों के रिकॉर्ड सुरक्षित रखने के लिए ऊपर सुरक्षा अनुभाग से ऐप लॉक चालू करें। खाता हटाने का अनुरोध नीचे डेटा अनुभाग से भेजें।",
                "mr" to "वरच्या सुरक्षा विभागात अ‍ॅप लॉक सुरू करा आणि खालच्या डेटा विभागात खाते हटवा.",
                "gu" to "ઉપરના સુરક્ષા વિભાગમાંથી એપ લોક ચાલુ કરો અને નીચેના ડેટા વિભાગમાંથી એકાઉન્ટ ડિલીટ કરો.",
                "bn" to "উপরের নিরাপত্তা বিভাগ থেকে অ্যাপ লক চালু করুন ও নিচের ডেটা বিভাগ থেকে অ্যাকাউন্ট মুছুন।",
                "ta" to "மேலே உள்ள பாதுகாப்பு பகுதியில் ஆப் லாக்கை இயக்கி, கீழே தரவு பகுதியில் கணக்கை நீக்கலாம்.",
                "te" to "పై భద్రత విభాగంలో యాప్ లాక్ ఆన్ చేసి, కింది డేటా విభాగంలో ఖాతా తొలగించండి.",
                "kn" to "ಮೇಲಿನ ಭದ್ರತಾ ವಿಭಾಗದಲ್ಲಿ ಆ್ಯಪ್ ಲಾಕ್ ಆನ್ ಮಾಡಿ ಮತ್ತು ಕೆಳಗಿನ ಡೇಟಾ ವಿಭಾಗದಲ್ಲಿ ಖಾತೆ ಅಳಿಸಿ.",
                "ml" to "മുകളിലെ സുരക്ഷാ വിഭാഗത്തിൽ ആപ്പ് ലോക്ക് ഓണാക്കി താഴെ ഡാറ്റ വിഭാഗത്തിൽ അക്കൗണ്ട് നീക്കാം.",
                "pa" to "ਉੱਪਰ ਸੁਰੱਖਿਆ ਵਿੱਚ ਐਪ ਲਾਕ ਚਾਲੂ ਕਰੋ ਅਤੇ ਹੇਠਾਂ ਡਾਟਾ ਵਿੱਚੋਂ ਖਾਤਾ ਮਿਟਾਓ।",
                "or" to "ଉପରେ ସୁରକ୍ଷାରେ ଆପ୍ ଲକ୍ ଚାଲୁ କରି ତଳେ ଡାଟାରେ ଖାତା ଡିଲିଟ୍ କରନ୍ତୁ।",
                "as" to "ওপৰৰ সুৰক্ষাত এপ লক অন কৰি তলৰ ডাটাৰ পৰা একাউণ্ট ডিলিট কৰক।",
                "ur" to "اوپر سیکیورٹی سیکشن میں ایپ لاک آن کریں اور نیچے ڈیٹا سیکشن سے اکاؤنٹ حذف کریں۔",
            ),
        ),
    )

    private val titleMap = mapOf(
        "en" to "Instant Help Assistant (Offline)",
        "hi" to "त्वरित सहायता चैटबॉट (ऑफ़लाइन)",
        "mr" to "त्वरित मदत चॅटबॉट (ऑफलाइन)",
        "gu" to "ઝડપી સહાય ચેટબોટ (ઓફલાઇન)",
        "bn" to "তাৎক্ষণিক সহায়তা চ্যাটবট (অফলাইন)",
        "ta" to "உடனடி உதவி சாட்பாட் (ஆஃப்லைன்)",
        "te" to "తక్షణ సహాయ చాట్‌బాట్ (ఆఫ్‌లైన్)",
        "kn" to "ತ್ವರಿತ ಸಹಾಯ ಚಾಟ್‌ಬಾಟ್ (ಆಫ್‌ಲೈನ್)",
        "ml" to "തൽക്ഷണ സഹായ ചാറ്റ്‌ബോട്ട് (ഓഫ്‌ലൈൻ)",
        "pa" to "ਤੁਰੰਤ ਸਹਾਇਤਾ ਚੈਟਬੌਟ (ਆਫ਼ਲਾਈਨ)",
        "or" to "ତୁରନ୍ତ ସହାୟତା ଚାଟବଟ୍ (ଅଫଲାଇନ୍)",
        "as" to "তাৎক্ষণিক সহায় চেটবট (অফলাইন)",
        "ur" to "فوری مدد چیٹ بوٹ (آف لائن)",
    )

    private val greetMap = mapOf(
        "en" to "Hi! Tap a quick question or type link, fees, bus, theme, or lock.",
        "hi" to "नमस्ते! किसी सवाल पर टैप करें या लिंक, फ़ीस, बस, थीम, या लॉक लिखें।",
        "mr" to "नमस्कार! प्रश्नावर टॅप करा किंवा लिंक, फी, बस, थीम लिहा.",
        "gu" to "નમસ્તે! પ્રશ્ન પર ટૅપ કરો અથવા લિંક, ફી, બસ, થીમ લખો.",
        "bn" to "নমস্কার! প্রশ্নে ট্যাপ করুন বা লিঙ্ক, ফি, বাস, থিম লিখুন।",
        "ta" to "வணக்கம்! கேள்வியைத் தட்டவும் அல்லது இணைப்பு, கட்டணம், தீம் என்று எழுதுங்கள்.",
        "te" to "నమస్కారం! ప్రశ్నపై ట్యాప్ చేయండి లేదా లింక్, ఫీజు, బస్సు, థీమ్ అని రాయండి.",
        "kn" to "ನಮಸ್ಕಾರ! ಪ್ರಶ್ನೆ ಟ್ಯಾಪ್ ಮಾಡಿ ಅಥವಾ ಲಿಂಕ್, ಶುಲ್ಕ, ಬಸ್, ಥೀಮ್ ಬರೆಯಿರಿ.",
        "ml" to "നമസ്കാരം! ചോദ്യം ടാപ്പ് ചെയ്യുക അല്ലെങ്കിൽ ലിങ്ക്, ഫീസ്, ബസ്, തീം എഴുതുക.",
        "pa" to "ਸਤ ਸ੍ਰੀ ਅਕਾਲ! ਸਵਾਲ 'ਤੇ ਟੈਪ ਕਰੋ ਜਾਂ ਲਿੰਕ, ਫੀਸ, ਬੱਸ, ਥੀਮ ਲਿਖੋ।",
        "or" to "ନମସ୍କାର! ପ୍ରଶ୍ନରେ ଟ୍ୟାପ୍ କରନ୍ତୁ ବା ଲିଙ୍କ୍, ଫି, ବସ୍, ଥିମ୍ ଲେଖନ୍ତୁ।",
        "as" to "নমস্কাৰ! প্ৰশ্নত টেপ কৰক বা লিংক, ফীচ, বাছ, থীম লিখক।",
        "ur" to "آداب! سوال پر ٹیپ کریں یا لنک، فیس، بس، تھیم لکھیں۔",
    )

    private val placeholderMap = mapOf(
        "en" to "Type your question…",
        "hi" to "अपना सवाल लिखें…",
        "mr" to "तुमचा प्रश्न लिहा…",
        "gu" to "તમારો પ્રશ્ન લખો…",
        "bn" to "আপনার প্রশ্ন লিখুন…",
        "ta" to "உங்கள் கேள்வியை எழுதுங்கள்…",
        "te" to "మీ ప్రశ్నను టైప్ చేయండి…",
        "kn" to "ನಿಮ್ಮ ಪ್ರಶ್ನೆ ಟೈಪ್ ಮಾಡಿ…",
        "ml" to "നിങ്ങളുടെ ചോദ്യം ടൈപ്പ് ചെയ്യുക…",
        "pa" to "ਆਪਣਾ ਸਵਾਲ ਲਿਖੋ…",
        "or" to "ଆପଣଙ୍କ ପ୍ରଶ୍ନ ଲେଖନ୍ତୁ…",
        "as" to "আপোনাৰ প্ৰশ্ন লিখক…",
        "ur" to "اپنا سوال لکھیں…",
    )

    fun title(langCode: String, isHindi: Boolean): String = pick(titleMap, langCode, isHindi)
    fun greeting(langCode: String, isHindi: Boolean): String = pick(greetMap, langCode, isHindi)
    fun placeholder(langCode: String, isHindi: Boolean): String = pick(placeholderMap, langCode, isHindi)
    fun question(item: ParentSupportFaqItem, langCode: String, isHindi: Boolean): String = pick(item.questionByLang, langCode, isHindi)
    fun answer(item: ParentSupportFaqItem, langCode: String, isHindi: Boolean): String = pick(item.answerByLang, langCode, isHindi)

    fun reply(query: String, langCode: String, isHindi: Boolean): String {
        val q = query.trim().lowercase()
        if (q.isBlank()) return greeting(langCode, isHindi)
        val match = faqs.firstOrNull { faq ->
            faq.keywords.any { kw -> q.contains(kw.lowercase()) }
        }
        return if (match != null) answer(match, langCode, isHindi) else greeting(langCode, isHindi)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentSupportChatbotCard(
    isHindi: Boolean,
    modifier: Modifier = Modifier,
    langCode: String = ParentRegionalLanguageRegistry.activeLanguageCode.value,
) {
    val arch = LocalParentPatternArchSpec.current
    val palette = LocalParentPatternPalette.current
    var input by remember { mutableStateOf("") }
    var messages by remember(langCode, isHindi) {
        mutableStateOf(listOf(ParentSupportChatMsg(0, false, ParentSupportChatbotEngine.greeting(langCode, isHindi))))
    }

    fun appendPair(q: String, a: String) {
        val next = (messages.lastOrNull()?.id ?: 0) + 1
        messages = (messages + ParentSupportChatMsg(next, true, q) + ParentSupportChatMsg(next + 1, false, a)).takeLast(6)
    }

    InfoCard(modifier = modifier, testTag = "parent_support_chatbot_card") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = palette.primary) // decorative
            Text(
                text = ParentSupportChatbotEngine.title(langCode, isHindi),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            ParentSupportChatbotEngine.faqs.forEach { faq ->
                val q = ParentSupportChatbotEngine.question(faq, langCode, isHindi)
                FilterChip(
                    selected = false,
                    onClick = { appendPair(q, ParentSupportChatbotEngine.answer(faq, langCode, isHindi)) },
                    label = { Text(q, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier
                        .heightIn(min = DesignTokens.Touch.minTarget)
                        .widthIn(min = DesignTokens.Touch.minTarget, max = 260.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("parent_faq_chip_${faq.id}"),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
            messages.forEach { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        shape = parentShapeFor(arch, arch.cornerSmallDp),
                        color = if (msg.isUser) palette.primaryContainer else palette.surfaceVariant,
                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f)),
                        modifier = Modifier.widthIn(max = 280.dp),
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.isUser) palette.onPrimaryContainer else palette.textPrimary,
                            modifier = Modifier.padding(DesignTokens.Spacing.xs),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            FormField(
                value = input,
                onValueChange = { input = it },
                label = ParentSupportChatbotEngine.placeholder(langCode, isHindi),
                singleLine = true,
                modifier = Modifier.weight(1f),
                testTag = "parent_faq_input",
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(DesignTokens.Touch.minTarget)
                    .background(palette.primary, parentShapeFor(arch, arch.cornerButtonDp)),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty()) {
                            appendPair(trimmed, ParentSupportChatbotEngine.reply(trimmed, langCode, isHindi))
                            input = ""
                        }
                    },
                    modifier = Modifier.testTag("parent_faq_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = ParentSupportChatbotEngine.title(langCode, isHindi),
                        tint = palette.onPrimary,
                    )
                }
            }
        }
    }
}
