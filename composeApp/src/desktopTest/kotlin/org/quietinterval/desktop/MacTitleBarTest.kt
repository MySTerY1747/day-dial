package org.quietinterval.desktop

import javax.swing.JRootPane
import kotlin.test.Test
import kotlin.test.assertEquals

class MacTitleBarTest {
    @Test fun usesTheFullContentAreaWithNativeWindowControls() {
        val root = JRootPane()
        root.configureMacTitleBar()
        assertEquals(true, root.getClientProperty("apple.awt.fullWindowContent"))
        assertEquals(true, root.getClientProperty("apple.awt.transparentTitleBar"))
        assertEquals(false, root.getClientProperty("apple.awt.windowTitleVisible"))
    }
}
