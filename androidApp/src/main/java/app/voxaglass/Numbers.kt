package app.voxaglass

import java.time.LocalDate

private val numeric = Regex("""(?<![\p{L}\d])(?:\d{1,2}\.\d{1,2}\.\d{4}|\d+(?:[ \u00a0\u202f]\d{3})*(?:[.,]\d+)?(?:[ \u00a0]?[₽%])?)(?![\p{L}\d])""")
private val ruMonths = "января февраля марта апреля мая июня июля августа сентября октября ноября декабря".split(' ')
private val enMonths = "January February March April May June July August September October November December".split(' ')
private val ruOrdinals = (
    "нулевое первое второе третье четвёртое пятое шестое седьмое восьмое девятое десятое " +
        "одиннадцатое двенадцатое тринадцатое четырнадцатое пятнадцатое шестнадцатое семнадцатое восемнадцатое девятнадцатое двадцатое"
    ).split(' ')
private val enOrdinals = (
    "zeroth first second third fourth fifth sixth seventh eighth ninth tenth eleventh twelfth thirteenth " +
        "fourteenth fifteenth sixteenth seventeenth eighteenth nineteenth twentieth"
    ).split(' ')

private fun form(n: Long, one: String, few: String, many: String) = when {
    n % 100 in 11L..14L -> many
    n % 10 == 1L -> one
    n % 10 in 2L..4L -> few
    else -> many
}

private fun feminine(text: String): String = when {
    text.endsWith("один") -> text.dropLast(4) + "одна"
    text.endsWith("два") -> text.dropLast(3) + "две"
    else -> text
}

private val unitsEn = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ')
private val unitsRu = "ноль один два три четыре пять шесть семь восемь девять десять одиннадцать двенадцать тринадцать четырнадцать пятнадцать шестнадцать семнадцать восемнадцать девятнадцать".split(' ')
private val tensEn = "- - twenty thirty forty fifty sixty seventy eighty ninety".split(' ')
private val tensRu = "- - двадцать тридцать сорок пятьдесят шестьдесят семьдесят восемьдесят девяносто".split(' ')
private val hundreds = "- сто двести триста четыреста пятьсот шестьсот семьсот восемьсот девятьсот".split(' ')
private val groupsEn = "- thousand million billion trillion quadrillion quintillion".split(' ')
private val groupsRu = "- тысяча миллион миллиард триллион квадриллион квинтиллион".split(' ')

private fun cardinalValue(n: Long, ru: Boolean): String {
    val units = if (ru) unitsRu else unitsEn
    if (n == 0L) return units.first()
    var value = n
    var rank = 0
    val groups = mutableListOf<String>()
    while (value > 0) {
        val group = (value % 1000).toInt()
        if (group > 0) {
            val words = mutableListOf<String>()
            val head = group / 100
            if (head != 0) words += if (ru) hundreds[head] else units[head] + " hundred"
            val rest = group % 100
            if (rest > 0) {
                val last = when {
                    rest < 20 -> units[rest]
                    rest % 10 == 0 -> if (ru) tensRu[rest / 10] else tensEn[rest / 10]
                    ru -> tensRu[rest / 10] + " " + units[rest % 10]
                    else -> tensEn[rest / 10] + "-" + units[rest % 10]
                }
                words += if (ru && rank == 1) feminine(last) else last
            }
            if (rank > 0) {
                val stem = groupsRu[rank]
                words += when {
                    !ru -> groupsEn[rank]
                    rank == 1 -> form(group.toLong(), "тысяча", "тысячи", "тысяч")
                    else -> form(group.toLong(), stem, stem + "а", stem + "ов")
                }
            }
            groups += words.joinToString(" ")
        }
        rank++
        value /= 1000
    }
    return groups.asReversed().joinToString(" ")
}

internal fun normalize(text: String, ru: Boolean): String {
    if (text.none(Char::isDigit)) return text
    fun cardinal(n: Long) = cardinalValue(n, ru)
    fun ordinal(n: Int): String {
        val words = if (ru) ruOrdinals else enOrdinals
        if (n <= 20) return words[n]
        if (n == 30) return if (ru) "тридцатое" else "thirtieth"
        return cardinal(n / 10 * 10L) + " " + words[n % 10]
    }
    fun year(n: Int): String {
        if (n == 2000) return "двухтысячного"
        val tail = if (n % 100 in 1..19) n % 100 else n % 10
        val last = when {
            tail != 0 -> if (tail == 3) "третьего" else ruOrdinals[tail].dropLast(2) + "ого"
            else -> mapOf(
                20 to "двадцатого",
                30 to "тридцатого",
                40 to "сорокового",
                50 to "пятидесятого",
                60 to "шестидесятого",
                70 to "семидесятого",
                80 to "восьмидесятого",
                90 to "девяностого",
            )[n % 100]
                ?: return cardinal(n.toLong())
        }
        val prefix = n - if (tail == 0) n % 100 else tail
        return if (prefix == 0) last else cardinal(prefix.toLong()) + " " + last
    }
    return numeric.replace(text) { match ->
        val raw = match.value.filterNot(Char::isWhitespace)
        if (raw.count { it == '.' } == 2) {
            val (day, month, y) = raw.split('.').map(String::toInt)
            if (runCatching { LocalDate.of(y, month, day) }.isFailure) return@replace match.value
            return@replace if (ru) {
                "${ordinal(day)} ${ruMonths[month - 1]} ${year(y)} года"
            } else {
                "${enMonths[month - 1]} ${ordinal(day)} ${cardinal(y.toLong())}"
            }
        }
        val parts = raw.trimEnd('%', '₽').split(',', '.')
        val integer = parts.first().toLongOrNull() ?: return@replace match.value
        val fraction = parts.getOrNull(1)
        val whole = cardinal(integer)
        val number = when {
            fraction == null -> whole
            !ru -> whole + " point " + fraction.map { cardinal(it.digitToInt().toLong()) }.joinToString(" ")
            fraction.length <= 3 -> {
                val n = fraction.toLong()
                val single = listOf("", "десятая", "сотая", "тысячная")[fraction.length]
                val multiple = single.dropLast(2) + "ых"
                feminine(whole) + " " + form(integer, "целая", "целых", "целых") + " " +
                    feminine(cardinal(n)) + " " + form(n, single, multiple, multiple)
            }
            else -> whole + " запятая " + fraction.map { cardinal(it.digitToInt().toLong()) }.joinToString(" ")
        }
        number + when (raw.last()) {
            '%' -> if (!ru) {
                " percent"
            } else if (fraction != null) {
                " процента"
            } else {
                form(integer, " процент", " процента", " процентов")
            }
            '₽' -> if (!ru) {
                (if (integer == 1L && fraction == null) " ruble" else " rubles")
            } else if (fraction != null) {
                " рубля"
            } else {
                form(integer, " рубль", " рубля", " рублей")
            }
            else -> ""
        }
    }
}
