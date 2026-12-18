package com.example.temperatureconverter

import kotlin.math.abs

enum class UnitOfTemperature(val absoluteZero: Double) {
    CELSIUS(-273.15),
    FAHRENHEIT(-459.67),
    KELVIN(0.0)
}

sealed interface ConversionResult {
    data class Success(val value: Double) : ConversionResult
    data object InvalidNumber : ConversionResult
    data object BelowAbsoluteZero : ConversionResult
}

fun convertTemperature(input: String, from: UnitOfTemperature, to: UnitOfTemperature): ConversionResult {
    val value = input.trim().replace('−', '-').replace(',', '.').toDoubleOrNull()
    if (value == null || !value.isFinite()) return ConversionResult.InvalidNumber
    if (value < from.absoluteZero) return ConversionResult.BelowAbsoluteZero

    val celsius = when (from) {
        UnitOfTemperature.CELSIUS -> value
        UnitOfTemperature.FAHRENHEIT -> (value - 32.0) * (5.0 / 9.0)
        UnitOfTemperature.KELVIN -> value - 273.15
    }
    val result = when {
        from == to -> value
        value == from.absoluteZero -> to.absoluteZero
        to == UnitOfTemperature.FAHRENHEIT -> celsius * (9.0 / 5.0) + 32.0
        to == UnitOfTemperature.KELVIN -> celsius + 273.15
        else -> celsius
    }
    if (!result.isFinite()) return ConversionResult.InvalidNumber
    return ConversionResult.Success(if (abs(result) < 0.005) 0.0 else result)
}
