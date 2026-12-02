package com.ultimate.launcher.data.search

/** Offline unit conversion for queries like "10 km to mi", "72 f in c", "5 kg lb". */
object UnitConverter {
    private enum class Dim { LENGTH, MASS, VOLUME, TEMP, SPEED, DATA, TIME, AREA }
    private data class U(val dim: Dim, val factor: Double, val label: String)

    private val units: Map<String, U> = buildMap {
        fun add(names: List<String>, u: U) = names.forEach { put(it, u) }
        add(listOf("mm", "millimeter", "millimeters"), U(Dim.LENGTH, 0.001, "mm"))
        add(listOf("cm", "centimeter", "centimeters"), U(Dim.LENGTH, 0.01, "cm"))
        add(listOf("m", "meter", "meters", "metre", "metres"), U(Dim.LENGTH, 1.0, "m"))
        add(listOf("km", "kilometer", "kilometers", "kilometre"), U(Dim.LENGTH, 1000.0, "km"))
        add(listOf("in", "inch", "inches"), U(Dim.LENGTH, 0.0254, "in"))
        add(listOf("ft", "foot", "feet"), U(Dim.LENGTH, 0.3048, "ft"))
        add(listOf("yd", "yard", "yards"), U(Dim.LENGTH, 0.9144, "yd"))
        add(listOf("mi", "mile", "miles"), U(Dim.LENGTH, 1609.344, "mi"))
        add(listOf("mg"), U(Dim.MASS, 1e-6, "mg"))
        add(listOf("g", "gram", "grams"), U(Dim.MASS, 0.001, "g"))
        add(listOf("kg", "kilogram", "kilograms", "kilo", "kilos"), U(Dim.MASS, 1.0, "kg"))
        add(listOf("lb", "lbs", "pound", "pounds"), U(Dim.MASS, 0.45359237, "lb"))
        add(listOf("oz", "ounce", "ounces"), U(Dim.MASS, 0.028349523125, "oz"))
        add(listOf("st", "stone"), U(Dim.MASS, 6.35029318, "st"))
        add(listOf("ml", "milliliter", "milliliters"), U(Dim.VOLUME, 0.001, "ml"))
        add(listOf("l", "liter", "liters", "litre", "litres"), U(Dim.VOLUME, 1.0, "L"))
        add(listOf("gal", "gallon", "gallons"), U(Dim.VOLUME, 3.785411784, "gal"))
        add(listOf("cup", "cups"), U(Dim.VOLUME, 0.2365882365, "cup"))
        add(listOf("floz"), U(Dim.VOLUME, 0.0295735295625, "fl oz"))
        add(listOf("c", "celsius"), U(Dim.TEMP, 0.0, "°C"))
        add(listOf("f", "fahrenheit"), U(Dim.TEMP, 1.0, "°F"))
        add(listOf("k", "kelvin"), U(Dim.TEMP, 2.0, "K"))
        add(listOf("kmh", "kph", "km/h"), U(Dim.SPEED, 1 / 3.6, "km/h"))
        add(listOf("mph"), U(Dim.SPEED, 0.44704, "mph"))
        add(listOf("ms", "m/s"), U(Dim.SPEED, 1.0, "m/s"))
        add(listOf("knot", "knots", "kn"), U(Dim.SPEED, 0.514444, "kn"))
        add(listOf("b", "byte", "bytes"), U(Dim.DATA, 1.0, "B"))
        add(listOf("kb"), U(Dim.DATA, 1024.0, "KB"))
        add(listOf("mb"), U(Dim.DATA, 1024.0 * 1024, "MB"))
        add(listOf("gb"), U(Dim.DATA, 1024.0 * 1024 * 1024, "GB"))
        add(listOf("tb"), U(Dim.DATA, 1024.0 * 1024 * 1024 * 1024, "TB"))
        add(listOf("s", "sec", "second", "seconds"), U(Dim.TIME, 1.0, "s"))
        add(listOf("min", "minute", "minutes"), U(Dim.TIME, 60.0, "min"))
        add(listOf("h", "hr", "hour", "hours"), U(Dim.TIME, 3600.0, "h"))
        add(listOf("day", "days"), U(Dim.TIME, 86400.0, "days"))
        add(listOf("week", "weeks"), U(Dim.TIME, 604800.0, "weeks"))
        add(listOf("m2", "sqm"), U(Dim.AREA, 1.0, "m²"))
        add(listOf("ft2", "sqft"), U(Dim.AREA, 0.09290304, "ft²"))
        add(listOf("acre", "acres"), U(Dim.AREA, 4046.8564224, "acre"))
        add(listOf("ha", "hectare", "hectares"), U(Dim.AREA, 10000.0, "ha"))
    }

    private val pattern = Regex("^\\s*(-?[0-9]+(?:[.,][0-9]+)?)\\s*([a-z/°0-9]+?)\\s*(?:to|in|->|=|\\s)\\s*([a-z/°0-9]+)\\s*$")

    data class Result(val value: Double, val from: String, val to: String, val text: String)

    fun convert(query: String): Result? {
        val m = pattern.find(query.lowercase().replace("°", "")) ?: return null
        val amount = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val from = units[m.groupValues[2]] ?: return null
        val to = units[m.groupValues[3]] ?: return null
        if (from.dim != to.dim) return null
        val v = if (from.dim == Dim.TEMP) convertTemp(amount, from.factor, to.factor) else amount * from.factor / to.factor
        return Result(v, from.label, to.label, "${Calculator.format(amount)} ${from.label} = ${Calculator.format(v)} ${to.label}")
    }

    private fun convertTemp(v: Double, from: Double, to: Double): Double {
        val c = when (from) { 0.0 -> v; 1.0 -> (v - 32) * 5 / 9; else -> v - 273.15 }
        return when (to) { 0.0 -> c; 1.0 -> c * 9 / 5 + 32; else -> c + 273.15 }
    }
}
