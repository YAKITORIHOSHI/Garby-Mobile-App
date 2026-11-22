package com.thesis.garby.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Customer support link (GarbySupport.kt), shown on Start and in the guide. */
class GarbySupportTest {
    @Test
    fun opensAnEmailToSupportWithTheSubjectFilledIn() {
        assertEquals("Contact Customer Support", GarbySupport.label)
        assertEquals("garby039@gmail.com", GarbySupport.address)
        assertEquals("mailto:garby039@gmail.com?subject=GARBY%20support", GarbySupport.mailto)
    }

    @Test
    fun encodesSpacesSeparatorsAndNonAsciiText() {
        assertEquals("a%20b%26c%3Dd%3F", GarbySupport.percentEncode("a b&c=d?"))
        assertEquals("Bin_1-2.3~", GarbySupport.percentEncode("Bin_1-2.3~"))
        assertEquals("caf%C3%A9", GarbySupport.percentEncode("café"))
    }
}
