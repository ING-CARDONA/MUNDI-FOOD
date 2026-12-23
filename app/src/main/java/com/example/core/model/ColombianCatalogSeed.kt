package com.example.core.model

/**
 * Helper para horarios por defecto al crear locales nuevos.
 * Ya no contiene locales ni promociones precargados; todo el catálogo es real y registrado en Firestore.
 */
object ColombianCatalogSeed {

    fun standardWeekSchedule(
        openHour: Int = 8,
        openMinute: Int = 0,
        closeHour: Int = 21,
        closeMinute: Int = 0,
        sundayCloseHour: Int = 19,
        mondayClosed: Boolean = false
    ): List<DaySchedule> = listOf(
        DaySchedule(1, "Lunes", openHour, openMinute, closeHour, closeMinute, closedAllDay = mondayClosed),
        DaySchedule(2, "Martes", openHour, openMinute, closeHour, closeMinute),
        DaySchedule(3, "Miércoles", openHour, openMinute, closeHour, closeMinute),
        DaySchedule(4, "Jueves", openHour, openMinute, closeHour, closeMinute),
        DaySchedule(5, "Viernes", openHour, openMinute, if (closeHour < 23) closeHour + 1 else closeHour, closeMinute),
        DaySchedule(6, "Sábado", openHour, openMinute, if (closeHour < 23) closeHour + 1 else closeHour, closeMinute),
        DaySchedule(7, "Domingo", openHour, openMinute, sundayCloseHour, 0)
    )

    val establishments: List<Establishment> = emptyList()

    val promotions: List<Promotion> = emptyList()
}
