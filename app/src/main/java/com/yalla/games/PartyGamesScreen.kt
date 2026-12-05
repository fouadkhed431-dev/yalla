package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

private data class PartyPrompt(val title: String, val hint: String, val answer: String)

private val partyPrompts = mapOf(
    "خمن الفيلم" to listOf(
        PartyPrompt("مدرس يكتشف أن لديه موهبة غريبة في الكوميديا", "فيلم مصري كوميدي قديم", "الناظر"),
        PartyPrompt("أربعة أصدقاء يدخلون في مغامرة بسبب حقيبة", "كوميديا ومواقف لا تنتهي", "صعيدي في الجامعة الأمريكية"),
        PartyPrompt("رجل بسيط يجد نفسه وسط عالم رجال الأعمال", "بطولة كوميدية مشهورة", "التجربة الدنماركية"),
        PartyPrompt("عائلة تسافر وتحدث لها سلسلة من المفارقات", "فيلم عائلي", "عسل أسود"),
        PartyPrompt("شاب صعيدي يدخل الجامعة الأمريكية في القاهرة", "بطولة أحمد السقا", "صعيدي في الجامعة الأمريكية"),
        PartyPrompt("رجل يكتشف أن زوجته تخفي عنه سرًا كبيرًا", "كوميديا اجتماعية", "مراتي مدير عام"),
        PartyPrompt("صحفي يتلقى معلومات عن جرائم وفساد من مصدر مجهول", "فيلم بطولة عادل إمام", "اللعب مع الكبار"),
        PartyPrompt("شاب بدين يحاول إيجاد الحب ويواجه نظرة المجتمع", "كوميديا مصرية", "إكس لارج")
    ),
    "مين أنا؟" to listOf(
        PartyPrompt("أنا نهر يمر في مصر والسودان", "جغرافيا", "نهر النيل"),
        PartyPrompt("أنا عالم مصري حصلت على نوبل في الكيمياء", "أحمد زويل", "أحمد زويل"),
        PartyPrompt("أنا مدينة مصرية تشتهر بمكتبتها القديمة", "على البحر المتوسط", "الإسكندرية"),
        PartyPrompt("أنا كوكب أحمر في المجموعة الشمسية", "فضاء", "المريخ"),
        PartyPrompt("أنا أكبر دولة عربية من حيث المساحة", "في شمال أفريقيا", "الجزائر"),
        PartyPrompt("أنا العنصر الذي رمزه الكيميائي O", "ضروري للتنفس", "الأكسجين"),
        PartyPrompt("أنا الحيوان المعروف بسفينة الصحراء", "يعيش في البيئات الصحراوية", "الجمل"),
        PartyPrompt("أنا الممر المائي الذي يربط البحر المتوسط بالبحر الأحمر", "مشروع ملاحي مصري شهير", "قناة السويس")
    ),
    "معلومات عامة" to listOf(
        PartyPrompt("كم عدد ألوان قوس قزح؟", "العدد أقل من عشرة", "سبعة"),
        PartyPrompt("ما عاصمة المغرب؟", "دولة في شمال أفريقيا", "الرباط"),
        PartyPrompt("ما أكبر محيط على الأرض؟", "يغطي جزءًا ضخمًا من الكوكب", "المحيط الهادئ"),
        PartyPrompt("كم ضلعًا للمسدس؟", "شكل هندسي", "ستة"),
        PartyPrompt("ما اللغة الرسمية في البرازيل؟", "ليست الإسبانية", "البرتغالية"),
        PartyPrompt("كم عدد كواكب المجموعة الشمسية؟", "بعد استبعاد بلوتو", "ثمانية"),
        PartyPrompt("ما أسرع حيوان بري؟", "من فصيلة السنوريات", "الفهد"),
        PartyPrompt("ما عاصمة اليابان؟", "مدينة كبرى في جزيرة هونشو", "طوكيو")
    ),
    "ممنوع تقول" to listOf(
        PartyPrompt("اشرح: القهوة", "ممنوع: بن، فنجان، كافيين", "القهوة"),
        PartyPrompt("اشرح: كرة القدم", "ممنوع: جول، ملعب، ماتش", "كرة القدم"),
        PartyPrompt("اشرح: الموبايل", "ممنوع: تليفون، شاشة، اتصال", "الموبايل"),
        PartyPrompt("اشرح: الأهرامات", "ممنوع: خوفو، الجيزة، فراعنة", "الأهرامات"),
        PartyPrompt("اشرح: المستشفى", "ممنوع: دكتور، مريض، علاج", "المستشفى"),
        PartyPrompt("اشرح: المدرسة", "ممنوع: مدرس، طالب، امتحان", "المدرسة"),
        PartyPrompt("اشرح: الطيارة", "ممنوع: سفر، مطار، طيار", "الطيارة"),
        PartyPrompt("اشرح: التليفزيون", "ممنوع: شاشة، قنوات، ريموت", "التليفزيون")
    ),
    "كمل المثل" to listOf(
        PartyPrompt("اللي اختشوا ...", "مثل مصري مشهور", "ماتوا"),
        PartyPrompt("امشي عدل يحتار ...", "أكمل المثل", "عدوك فيك"),
        PartyPrompt("على قد لحافك ...", "مثل عن الإمكانيات", "مد رجليك"),
        PartyPrompt("القرد في عين أمه ...", "أكمل المثل", "غزال"),
        PartyPrompt("الكتاب باين من ...", "مثل عن الانطباع الأول", "عنوانه"),
        PartyPrompt("اللي بيته من إزاز ...", "مثل عن عدم انتقاد الآخرين", "مايرميش الناس بالطوب"),
        PartyPrompt("اسأل مجرب ولا تسأل ...", "مثل عن الخبرة", "طبيب"),
        PartyPrompt("الطيور على أشكالها ...", "مثل عن التشابه", "تقع")
    ),
    "تمثيل وتخمين" to listOf(
        PartyPrompt("مثّل من غير كلام: واحد بيدور على مفتاح ضايع", "ممنوع الكلام أو إصدار أصوات", "البحث عن المفتاح"),
        PartyPrompt("مثّل: شخص بيحاول يصحي حد نومه تقيل", "استخدم الحركة فقط", "تصحية شخص"),
        PartyPrompt("مثّل: واحد اتأخر على الشغل", "استخدم الحركة فقط", "التأخير"),
        PartyPrompt("مثّل: حد بياكل حاجة سخنة جدًا", "استخدم الحركة فقط", "أكل ساخن"),
        PartyPrompt("مثّل: شخص نسي كلمة السر", "استخدم الحركة فقط", "نسيان كلمة السر"),
        PartyPrompt("مثّل: واحد بيحاول يفتح برطمان مقفول", "استخدم الحركة فقط", "فتح برطمان"),
        PartyPrompt("مثّل: شخص شاف صرصار فجأة", "استخدم الحركة فقط", "الخوف من الصرصار"),
        PartyPrompt("مثّل: واحد بيجري للحاق بالأتوبيس", "استخدم الحركة فقط", "اللحاق بالأتوبيس")
    ),
    "خمن الأغنية" to listOf(
        PartyPrompt("غنّي اللحن أو دندن من غير كلمات", "اختار أغنية عربية معروفة", "الفريق يخمّن اسم الأغنية"),
        PartyPrompt("صف الأغنية بكلماتك من غير ذكر كلماتها", "أغنية مصرية", "الفريق يخمّن الأغنية"),
        PartyPrompt("دندن أغنية من أفلام الأبيض والأسود", "ممنوع ذكر اسم الفيلم", "الفريق يخمّن الأغنية"),
        PartyPrompt("اختار أغنية وطنية ودندن لحنها", "من غير كلمات", "الفريق يخمّن الأغنية"),
        PartyPrompt("دندن أغنية أطفال معروفة", "من غير كلمات", "الفريق يخمّن الأغنية"),
        PartyPrompt("صف إحساس أغنية حزينة من غير ذكر كلماتها", "أغنية عربية", "الفريق يخمّن الأغنية")
    ),
    "صح ولا غلط" to listOf(
        PartyPrompt("الشمس نجم وليست كوكبًا", "معلومة فلكية", "صح"),
        PartyPrompt("القاهرة تقع على البحر المتوسط", "جغرافيا مصر", "غلط"),
        PartyPrompt("الأخطبوط لديه ثلاثة قلوب", "عالم الحيوان", "صح"),
        PartyPrompt("الصوت ينتقل في الفراغ", "فيزياء", "غلط"),
        PartyPrompt("القمر يعكس ضوء الشمس", "علوم", "صح"),
        PartyPrompt("الخفاش من الطيور", "عالم الحيوان", "غلط"),
        PartyPrompt("الماء النقي يغلي عند 100 درجة مئوية عند الضغط الجوي القياسي", "علوم", "صح"),
        PartyPrompt("عدد عظام الإنسان البالغ 206 عظمة تقريبًا", "جسم الإنسان", "صح")
    )
)

@Composable
fun PartyGamesScreen(onBack: () -> Unit) {
    var selected by remember { mutableStateOf("خمن الفيلم") }
    var promptIndex by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var teamOne by remember { mutableIntStateOf(0) }
    var teamTwo by remember { mutableIntStateOf(0) }
    var teamTurn by remember { mutableIntStateOf(1) }
    var round by remember { mutableIntStateOf(1) }

    val categories = partyPrompts.keys.toList()
    val prompts = partyPrompts[selected].orEmpty()
    val prompt = prompts[promptIndex % prompts.size]

    fun nextPrompt() {
        promptIndex = (promptIndex + 1) % prompts.size
        revealed = false
        round += 1
        teamTurn = if (teamTurn == 1) 2 else 1
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                    Spacer(Modifier.weight(1f))
                    Text("YALLA • PARTY", color = Color(0xFF9BA7BA), fontSize = 10.sp, letterSpacing = 1.5.sp)
                }
                Text("لمة صحاب", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
                Text("اختاروا لعبة، اقسموا نفسكم فريقين، وابدأوا التحدي.", color = Color(0xFF9BA7BA), fontSize = 13.sp)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("الفريق الأول" to teamOne, "الفريق الثاني" to teamTwo).forEachIndexed { index, pair ->
                        Column(
                            Modifier.weight(1f).background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(pair.first, color = Color(0xFF9BA7BA), fontSize = 11.sp)
                            Text(pair.second.toString(), color = Color(0xFF45D6D0), fontSize = 28.sp, fontWeight = FontWeight.Black)
                            Text(if (teamTurn == index + 1) "دوركم" else "بانتظاركم", color = Color.White, fontSize = 10.sp)
                        }
                    }
                }
            }
            item {
                Text("اختاروا التحدي", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    categories.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            pair.forEach { category ->
                                val active = category == selected
                                Surface(
                                    Modifier.weight(1f).clickable {
                                        selected = category
                                        promptIndex = 0
                                        revealed = false
                                    },
                                    color = if (active) Color(0xFF45D6D0) else Color(0xFF252D40),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(category, color = if (active) Color(0xFF10131C) else Color.White,
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 5.dp),
                                        textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(0xFF233B50), Color(0xFF24243A))
                        ), RoundedCornerShape(20.dp)
                    ).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("الجولة $round", color = Color(0xFFE6BD76), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("الفريق $teamTurn", color = Color.White, fontSize = 12.sp)
                    }
                    Text(prompt.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    Text(prompt.hint, color = Color(0xFFB7C2D2), fontSize = 13.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (revealed) {
                        Surface(color = Color(0xFF102B24), shape = RoundedCornerShape(12.dp)) {
                            Text("الإجابة: ${prompt.answer}", color = Color(0xFF45D6D0), fontSize = 17.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(13.dp),
                                textAlign = TextAlign.Center)
                        }
                    }
                    Button(onClick = { revealed = !revealed }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF252D40))) {
                        Text(if (revealed) "إخفاء الإجابة" else "إظهار الإجابة")
                    }
                    Button(onClick = {
                        if (teamTurn == 1) teamOne++ else teamTwo++
                        nextPrompt()
                    }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF45D6D0), contentColor = Color(0xFF10131C))) {
                        Text("نقطة للفريق $teamTurn • التالي", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { nextPrompt() }, modifier = Modifier.fillMaxWidth()) {
                        Text("تخطي التحدي", color = Color.White)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { teamOne = 0; teamTwo = 0; round = 1; promptIndex = 0; teamTurn = 1; revealed = false },
                        modifier = Modifier.weight(1f)) { Text("تصفير النتيجة", color = Color.White) }
                    Button(onClick = { selected = categories.random(); promptIndex = 0; revealed = false },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF252D40))) {
                        Text("اختيار عشوائي", color = Color.White)
                    }
                }
            }
        }
    }
}
