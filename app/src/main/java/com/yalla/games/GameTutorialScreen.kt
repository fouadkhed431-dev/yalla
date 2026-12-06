package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DemoStep(val title: String, val explanation: String, val example: String)

private fun tutorialSteps(game: String): List<DemoStep> {
    val key = game.removeSuffix(" Online")
    return when (key) {
        "Dominoes" -> listOf(
            DemoStep("وزّع القطع", "في الدومينو الكلاسيكي يحصل كل لاعب على قطعته السرية، وتبقى القطع غير الموزعة للسحب.", "كل قطعة لها طرفان، مثل 6|3."),
            DemoStep("ابدأ السلسلة", "ضع قطعة تطابق أحد طرفي السلسلة المفتوحين. يمكن تدوير القطعة لتطابق الطرف.", "إذا كان الطرف المفتوح 6، يمكنك لعب 6|2."),
            DemoStep("اسحب أو مرّر", "إذا لم تملك قطعة مناسبة، اسحب من المخزون حسب قواعد الطاولة. مرّر فقط عندما لا تستطيع اللعب.", "الهدف التخلص من القطع أو إنهاء الجولة بأقل مجموع نقاط.")
        )
        "Basra" -> listOf(
            DemoStep("ابدأ بأوراقك", "يحصل كل لاعب على أوراق، وتوضع بعض الأوراق مكشوفة على الطاولة.", "اختر ورقة من يدك في دورك."),
            DemoStep("اجمع من الطاولة", "يمكن للورقة أن تلتقط ورقة مساوية لها أو مجموعة أوراق مجموعها يساوي قيمتها وفق قواعد بصرة.", "الولد J يلتقط أوراق الطاولة في القواعد الشائعة."),
            DemoStep("احسب النقاط", "تُحسب الأوراق الملتقطة والبصرة وفق نظام النقاط المتفق عليه، ثم تبدأ جولة جديدة.", "حاول ألا تترك للطرف الآخر فرصة بصرة سهلة.")
        )
        "Tarneeb" -> listOf(
            DemoStep("المزايدة", "كل لاعب يقدّر عدد اللمات التي يستطيع فريقه الفوز بها، وتحدد أعلى مزايدة عدد اللمات والحكم.", "الفريق الفائز بالمزايدة يلتزم بتحقيق العدد المعلن."),
            DemoStep("اختر الحكم", "يحدد صاحب أعلى مزايدة نوع الحكم، ثم يبدأ اللعب ويجب اتباع النوع إذا كان متاحًا.", "إذا بدأت لمة بالقلوب ولديك قلب، العب قلبًا."),
            DemoStep("احسب نتيجة الفريق", "الفريق المزايد يسعى لتحقيق عقده، والفريق الآخر يحاول إسقاطه.", "تُسجل نتيجة الجولة حسب العقد واللمات الفعلية.")
        )
        "Trix" -> listOf(
            DemoStep("اختر المملكة", "تتكون تريكس من عدة عقود/ممالك، ولكل عقد هدف مختلف.", "قد يكون الهدف تجنب أخذ اللمات أو جمع أوراق محددة."),
            DemoStep("العب وفق العقد", "تتغير طريقة احتساب النقاط باختلاف العقد؛ راقب الأوراق التي خرجت.", "في عقد اللمات السلبية، تجنب الفوز باللمة."),
            DemoStep("أنهِ العقود", "تكتمل المملكة بعد تنفيذ العقود المتفق عليها، ثم تقارن النقاط النهائية.", "الفائز هو صاحب أفضل مجموع وفق جدول العقد.")
        )
        "Estimation" -> listOf(
            DemoStep("قدّر اللمات", "كل لاعب يعلن عدد اللمات المتوقع الفوز بها قبل اللعب.", "توقع 3 لمات يعني أنك تحاول الفوز بثلاث بالضبط."),
            DemoStep("العب الورق", "اتبع النوع إن استطعت، واستخدم الحكم للفوز باللمة عند الحاجة.", "أعلى ورقة من النوع أو الحكم تفوز وفق ترتيب اللعبة."),
            DemoStep("طابق تقديرك", "بعد انتهاء الأوراق، قارن اللمات الفعلية بتوقعك وسجل النقاط.", "تحقيق التوقع يمنحك نقاط العقد.")
        )
        "Rummy" -> listOf(
            DemoStep("اسحب ورقة", "ابدأ دورك بسحب ورقة من كومة السحب أو كومة الرمي حسب القواعد.", "احتفظ بالورقة التي تكمل مجموعة أو تسلسلًا."),
            DemoStep("كوّن مجموعات", "المجموعة أوراق متساوية الرقم، والتسلسل أوراق متتابعة من النوع نفسه.", "7♥ 7♣ 7♦ مجموعة، و4♠ 5♠ 6♠ تسلسل."),
            DemoStep("ارمِ وأنهِ", "اختم دورك برمي ورقة. حاول ترتيب يدك وإنهاء الجولة وفق شرط اللعبة.", "تختلف شروط النزول والإغلاق بين نسخ رامي.")
        )
        "400" -> listOf(
            DemoStep("وزّع وابدأ المزايدة", "يتنافس فريقان من لاعبين. يقدّر اللاعبون عدد اللمات التي يمكن لفريقهم تحقيقها.", "تُحدد المزايدة التزام الفريق في الجولة."),
            DemoStep("نفّذ اللعب", "اتبع النوع إن كان متاحًا، واستخدم الحكم وفق ترتيب اللعبة.", "التعاون مع شريكك مهم لتأمين اللمات."),
            DemoStep("سجّل النقاط", "قارن اللمات المحققة بالعقد، ثم حدّث مجموع الفريقين.", "تحقيق العقد يضيف نقاطًا، وفشله يخصم وفق نظام 400.")
        )
        "41" -> listOf(
            DemoStep("افهم الهدف", "لعبة ورق تنافسية بنظام نقاط ومزايدة/حكم بحسب النسخة المستخدمة.", "اتفق اللاعبون على قواعد النسخة قبل بدء الجولة."),
            DemoStep("خطط للّمة", "راقب الأوراق التي خرجت وحاول تقدير قوة يدك قبل الالتزام.", "لا تستهلك ورقة قوية بلا داعٍ."),
            DemoStep("راجع النتيجة", "تُحسب نقاط الجولة وتُضاف إلى المجموع حتى يصل لاعب أو فريق إلى شرط الفوز.", "يعرض التطبيق نتيجة كل جولة ومجموع النقاط.")
        )
        "Tawla" -> listOf(
            DemoStep("حرّك حسب النرد", "ارمِ حجرَي النرد، وحرك أحجارك بعدد الخانات الظاهر مع الالتزام بالحركات القانونية.", "يمكن تقسيم الرقمين على حجرين مختلفين."),
            DemoStep("اضرب أو حصّن", "يمكن ضرب حجر منفرد للخصم، بينما تكوين نقطتين أو أكثر يحمي النقطة.", "لا تترك حجرًا منفردًا مكشوفًا دون داعٍ."),
            DemoStep("أخرج أحجارك", "بعد إدخال كل أحجارك إلى منطقتك، ابدأ إخراجها للفوز.", "أول لاعب يخرج كل أحجاره يفوز.")
        )
        "Ludo" -> listOf(
            DemoStep("أخرج قطعة", "تحتاج عادةً إلى الرقم 6 لإخراج قطعة من منطقة البداية.", "اضغط النرد ثم اختر القطعة المؤهلة."),
            DemoStep("تقدم واحذر", "حرّك القطع حول المسار، ويمكنك إعادة قطعة الخصم عند الوقوف على خانتها غير الآمنة.", "الخانات الآمنة تحمي القطع من الإعادة."),
            DemoStep("ادخل منطقة النهاية", "أوصل قطعك إلى المسار النهائي وأدخلها إلى البيت بالعدد المطلوب.", "أول لاعب يُدخل كل قطعه يفوز.")
        )
        "Dama" -> listOf(
            DemoStep("تحرك قطريًا", "تحرك القطع العادية قطريًا وفق اتجاه الحركة المعتمد في النسخة.", "اختر خانة قطرية فارغة ومسموحًا بها."),
            DemoStep("اقفز للأسر", "إذا وجدت قطعة خصم وخانة فارغة خلفها، اقفز فوقها لأسرها. قد يكون الأسر إجباريًا.", "افحص كل اتجاه قبل تنفيذ النقلة."),
            DemoStep("اصنع ملكًا", "عند الوصول إلى الصف الأخير، تتحول القطعة إلى ملك وتكتسب مدى حركة أكبر حسب القواعد.", "الفوز يكون بأسر قطع الخصم أو منعه من الحركة.")
        )
        "Chess" -> listOf(
            DemoStep("افهم حركة القطع", "لكل قطعة حركة مختلفة: الملك خطوة، والرخ مستقيم، والفيل قطري، والحصان على شكل L.", "الوزير يجمع حركة الرخ والفيل."),
            DemoStep("هاجم واحمِ الملك", "الهدف وضع ملك الخصم في كش مات؛ لا يجوز ترك ملكك تحت الكش.", "عند الكش يجب إزالة التهديد فورًا."),
            DemoStep("أنهِ المباراة", "تنتهي المباراة بكش مات أو تعادل وفق الحالات القانونية.", "فكر في سلامة الملك قبل مطاردة القطع.")
        )
        "UNO" -> listOf(
            DemoStep("طابق اللون أو الرقم", "في دورك العب ورقة تطابق لون الورقة العليا أو رقمها/رمزها.", "على أحمر 5، العب أي 5 أو ورقة حمراء."),
            DemoStep("استخدم الأوراق الخاصة", "تبديل الاتجاه والتخطي والسحب وتغيير اللون تقلب مجرى الجولة.", "ورقة تغيير اللون تسمح لك باختيار اللون التالي."),
            DemoStep("أعلن UNO", "عندما يتبقى معك ورقة واحدة، أعلن UNO وفق قواعد اللعب.", "أول لاعب يتخلص من كل أوراقه يفوز بالجولة.")
        )
        else -> listOf(
            DemoStep("تعرّف على الهدف", "تعرض هذه الجولة التعليمية الفكرة الأساسية للعبة قبل دخول المباراة.", "ابدأ بفهم ترتيب الدور وشروط الفوز."),
            DemoStep("نفّذ دورك", "اتبع القواعد الظاهرة على الطاولة، وراقب أدوار بقية اللاعبين.", "فكر في خطوتك التالية قبل اللعب."),
            DemoStep("احسم الجولة", "طبّق شرط الفوز وراجع النتيجة قبل بدء جولة جديدة.", "اللعب النظيف واحترام الدور جزء من متعة Yalla.")
        )
    }
}


private data class TutorialQuiz(val question: String, val options: List<String>, val answer: Int)

private fun tutorialQuiz(game: String, step: Int): TutorialQuiz {
    val key = game.removeSuffix(" Online")
    val items = when (key) {
        "Dominoes" -> listOf(
            TutorialQuiz("الطرف المفتوح 6؛ أي قطعة تصلح؟", listOf("2|4", "6|3", "1|1"), 1),
            TutorialQuiz("أين تضع القطعة؟", listOf("تطابق طرفًا مفتوحًا", "في أي مكان", "فوق قطعة أخرى"), 0),
            TutorialQuiz("متى تمرّر؟", listOf("عندما لا توجد حركة قانونية", "بعد كل دور", "متى تشاء"), 0))
        "UNO" -> listOf(
            TutorialQuiz("على الطاولة أحمر 5؛ ماذا يمكنك لعبه؟", listOf("أزرق 2", "أحمر 9", "أخضر 1"), 1),
            TutorialQuiz("ماذا تفعل بطاقة تغيير اللون؟", listOf("تختار اللون التالي", "تنهي اللعبة", "تعيد التوزيع"), 0),
            TutorialQuiz("متى تعلن UNO؟", listOf("عندما يتبقى كارت واحد", "عند السحب", "بداية الجولة"), 0))
        "Chess" -> listOf(
            TutorialQuiz("أي قطعة تتحرك على شكل L؟", listOf("الفيل", "الحصان", "الرخ"), 1),
            TutorialQuiz("ماذا تفعل إذا أصبح ملكك في كش؟", listOf("تزيل التهديد", "تتجاهله", "تحرك بيدقًا عشوائيًا"), 0),
            TutorialQuiz("ما الذي ينهي المباراة بالفوز؟", listOf("كش مات", "أخذ أي بيدق", "تحريك الملك مرتين"), 0))
        "Basra" -> listOf(
            TutorialQuiz("أي ورقة تلتقط أوراق الطاولة في القواعد الشائعة؟", listOf("الولد J", "الآس فقط", "أي ورقة سوداء"), 0),
            TutorialQuiz("متى تلتقط مجموعة أوراق؟", listOf("عندما يساوي مجموعها قيمة ورقتك", "عندما تتشابه ألوانها", "دائمًا"), 0),
            TutorialQuiz("ما الذي يجب مراقبته؟", listOf("فرص البصرة للخصم", "لون ظهر الورق", "ترتيب المقاعد"), 0))
        "Tarneeb", "Estimation", "400", "41" -> listOf(
            TutorialQuiz("ماذا تعني المزايدة؟", listOf("عدد اللمات المتوقع", "عدد الأوراق", "لون الحكم"), 0),
            TutorialQuiz("إذا بدأت اللمة بنوع تملكه؟", listOf("تتبع النوع", "تلعب أي نوع", "تمرّر تلقائيًا"), 0),
            TutorialQuiz("ما المهم بعد اللمة؟", listOf("مقارنة اللمات بالعقد", "إعادة خلط ورقة", "تغيير المقاعد"), 0))
        "Trix" -> listOf(
            TutorialQuiz("هل يختلف هدف كل عقد في تريكس؟", listOf("نعم", "لا"), 0),
            TutorialQuiz("في عقد اللمات السلبية، ماذا تتجنب؟", listOf("الفوز باللمة", "متابعة النوع", "النظر للأوراق"), 0),
            TutorialQuiz("متى تكتمل المملكة؟", listOf("بعد تنفيذ العقود", "بعد أول دور", "عند سحب ورقة"), 0))
        "Rummy" -> listOf(
            TutorialQuiz("أي مجموعة صحيحة؟", listOf("7♥ 7♣ 7♦", "2♥ 5♣ 9♦", "3♠ 3♥ 4♦"), 0),
            TutorialQuiz("أي تسلسل صحيح؟", listOf("4♠ 5♠ 6♠", "4♠ 6♠ 8♠", "4♠ 5♥ 6♣"), 0),
            TutorialQuiz("كيف تنهي دورك غالبًا؟", listOf("برمي ورقة", "بإخفاء الأوراق", "بتمرير الدور"), 0))
        "Tawla" -> listOf(
            TutorialQuiz("ماذا تفعل بحجر منفرد؟", listOf("تحاول حمايته", "تتركه دائمًا", "تخرجه فورًا"), 0),
            TutorialQuiz("متى تضرب حجر الخصم؟", listOf("إذا كان منفردًا", "إذا كان محصنًا", "في أي نقطة"), 0),
            TutorialQuiz("متى تبدأ إخراج الأحجار؟", listOf("بعد دخولها منطقتك", "بعد رمية واحدة", "بعد ضرب حجرين"), 0))
        "Ludo" -> listOf(
            TutorialQuiz("ما الرقم المطلوب عادةً لإخراج قطعة؟", listOf("1", "4", "6"), 2),
            TutorialQuiz("ماذا يحدث عند الوقوف على قطعة خصم غير آمنة؟", listOf("تعود للبداية", "تفوز فورًا", "تتوقف اللعبة"), 0),
            TutorialQuiz("كيف تفوز؟", listOf("إدخال كل قطعك للبيت", "إخراج قطعة واحدة", "جمع أكبر نرد"), 0))
        "Dama" -> listOf(
            TutorialQuiz("كيف تتحرك القطعة العادية؟", listOf("قطريًا", "أفقيًا فقط", "للخلف دائمًا"), 0),
            TutorialQuiz("متى يمكن الأسر؟", listOf("فوق قطعة خصم إلى خانة فارغة", "فوق قطعة صديقة", "في أي وقت"), 0),
            TutorialQuiz("ماذا يحدث عند بلوغ الصف الأخير؟", listOf("تترقى إلى ملك", "تخرج من اللعب", "تعود للبداية"), 0))
        else -> listOf(
            TutorialQuiz("ما أفضل أسلوب للعب؟", listOf("التفكير واحترام الدور", "اللعب دون تركيز", "تجاهل القواعد"), 0),
            TutorialQuiz("ماذا تفعل قبل الحركة؟", listOf("تتأكد أنها قانونية", "تتخطى دورك", "تغير القواعد"), 0),
            TutorialQuiz("ما روح Yalla؟", listOf("اللعب النظيف والمتعة", "التعصب والغضب", "إفساد اللعب"), 0))
    }
    return items[step.coerceIn(0, items.lastIndex)]
}

@Composable
fun GameTutorialScreen(game: String, onBack: () -> Unit, onStart: () -> Unit = onBack) {
    val steps = remember(game) { tutorialSteps(game) }
    var index by remember(game) { mutableIntStateOf(0) }
    val step = steps[index]
    var selectedAnswer by remember(game, index) { mutableIntStateOf(-1) }
    val quiz = remember(game, index) { tutorialQuiz(game, index) }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF090D18)) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFFE0BD75), modifier = Modifier.clickable(onClick = onBack))
                Text("تخطي الشرح", color = Color(0xFFE0BD75), modifier = Modifier.clickable(onClick = onStart))
            }
            Text("LEARN TO PLAY", color = Color(0xFFE0BD75), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(game.removeSuffix(" Online"), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text("جولة تعليمية تفاعلية", color = Color(0xFF9AA4B5), fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(5.dp).background(
                        if (i <= index) Color(0xFFC69A48) else Color(0xFF263247), RoundedCornerShape(8.dp)
                    ))
                }
            }
            Text("الخطوة ${index + 1} من ${steps.size}", color = Color(0xFF9AA4B5), fontSize = 12.sp)
            Column(
                Modifier.fillMaxWidth().weight(1f).background(Color(0xFF151D2C), RoundedCornerShape(22.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(step.title, color = Color(0xFFE0BD75), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(step.explanation, color = Color.White, fontSize = 16.sp, lineHeight = 25.sp)
                Divider(color = Color(0xFF344158))
                Text("مثال", color = Color(0xFFE0BD75), fontWeight = FontWeight.Bold)
                Text(step.example, color = Color(0xFFB9C3D2), fontSize = 14.sp, lineHeight = 22.sp)
                Divider(color = Color(0xFF344158))
                Text("اختبر فهمك", color = Color(0xFFE0BD75), fontWeight = FontWeight.Bold)
                Text(quiz.question, color = Color.White, fontSize = 14.sp)
                quiz.options.forEachIndexed { optionIndex, option ->
                    val chosen = selectedAnswer == optionIndex
                    val correct = selectedAnswer >= 0 && optionIndex == quiz.answer
                    Row(
                        Modifier.fillMaxWidth()
                            .background(
                                if (correct) Color(0xFF214A3C)
                                else if (chosen) Color(0xFF49313A) else Color(0xFF202B3D),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedAnswer = optionIndex }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (chosen) "●" else "○", color = Color(0xFFE0BD75))
                        Spacer(Modifier.width(9.dp))
                        Text(option, color = Color.White, fontSize = 13.sp)
                    }
                }
                if (selectedAnswer >= 0) {
                    Text(
                        if (selectedAnswer == quiz.answer) "إجابة صحيحة — أحسنت!" else "إجابة غير صحيحة، حاول مرة أخرى.",
                        color = if (selectedAnswer == quiz.answer) Color(0xFF8AD5AE) else Color(0xFFFFA0A0),
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("PLAY FAIR • PLAY FRIENDLY", color = Color(0xFF78869B), fontSize = 10.sp, letterSpacing = 1.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { index = (index - 1).coerceAtLeast(0) }, enabled = index > 0, modifier = Modifier.weight(1f)) {
                    Text("السابق")
                }
                Button(
                    onClick = { if (index < steps.lastIndex) index++ else onStart() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC69A48), contentColor = Color(0xFF090D18))
                ) { Text(if (index == steps.lastIndex) "ابدأ اللعب" else "التالي", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
