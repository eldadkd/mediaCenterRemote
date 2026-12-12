package com.eldadkd.mediacenter.util

import org.junit.Assert.assertEquals
import org.junit.Test

class KodiLabelsTest {
    @Test fun stripsColour() = assertEquals("100% Café", KodiLabels.clean("[COLOR yellow]100% Café[/COLOR]"))
    @Test fun stripsBold() = assertEquals("מוזיקה", KodiLabels.clean("[B]מוזיקה[/B]"))
    @Test fun stripsNestedAndBreaks() = assertEquals(
        "עברי שש – שידור חי ♪ שיר",
        KodiLabels.clean("[B]עברי שש – שידור חי[/B]   [COLOR FFAAAAAA]♪ שיר[/COLOR]"),
    )
    @Test fun keepsOtherBrackets() = assertEquals("Song [Live]", KodiLabels.clean("Song [Live]"))
    @Test fun nullIsEmpty() = assertEquals("", KodiLabels.clean(null))
}
