package com.example.rfidspoolman

/**
 * Справочники материалов и форматов метки.
 * Вынесено из MainActivity: исходные значения не менялись.
 */
object MaterialsCatalog {

    val formats = listOf("Anycubic ACE", "OpenSpool", "OpenTag3D", "Flashforge (AD5X)")

    val materials = listOf("PLA", "PETG", "ABS", "ASA", "TPU", "PA", "PC", "HIPS", "PVA")

    /** [nozzleMin, nozzleMax, bedMin, bedMax] для автозаполнения температур */
    val presets = mapOf(
        "PLA" to listOf(200, 220, 55, 65),
        "PETG" to listOf(230, 250, 70, 85),
        "ABS" to listOf(240, 260, 95, 110),
        "ASA" to listOf(245, 265, 95, 110),
        "TPU" to listOf(210, 230, 40, 60),
        "PA" to listOf(255, 285, 80, 100),
        "PC" to listOf(260, 290, 100, 120),
        "HIPS" to listOf(230, 250, 90, 110),
        "PVA" to listOf(190, 210, 45, 60)
    )

    /** Плотность г/см3 для расчёта остатка филамента */
    val densities = mapOf(
        "PLA" to 1.24,
        "PETG" to 1.27,
        "ABS" to 1.04,
        "ASA" to 1.07,
        "TPU" to 1.21,
        "PA" to 1.14,
        "PC" to 1.20,
        "HIPS" to 1.04,
        "PVA" to 1.19
    )
}
