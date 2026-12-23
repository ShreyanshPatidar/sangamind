package com.sangamind.heyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdaterTest {
    @Test fun readsVersionFile() {
        assertEquals(Updater.Latest(42, "0.1.42"), Updater.parse("""{"versionCode": 42, "versionName": "0.1.42"}"""))
        assertEquals(Updater.Latest(7, "7"), Updater.parse("""{"versionCode":7}"""))
    }

    @Test fun rejectsJunk() {
        assertNull(Updater.parse("<html>Not Found</html>"))
        assertNull(Updater.parse(""))
    }
}
