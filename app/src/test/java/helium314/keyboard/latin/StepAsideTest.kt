// SPDX-License-Identifier: GPL-3.0-only
// Adripio
package helium314.keyboard.latin

import helium314.keyboard.latin.utils.Box
import helium314.keyboard.latin.utils.StepAsideMove
import helium314.keyboard.latin.utils.stepAside
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StepAsideTest {
    private val screen = Box(0, 0, 1000, 2000)
    private fun keyboard(top: Int) = Box(100, top, 900, top + 600)

    @Test fun staysIfNothingIsCovered() =
        assertNull(stepAside(keyboard(1000), screen, Box(0, 100, 1000, 200), Box(0, 120, 1000, 180)))

    @Test fun goesAboveAFieldAtTheBottom() = assertEquals(StepAsideMove(1200, true, true, "field"),
        stepAside(keyboard(1400), screen, Box(0, 1800, 1000, 1900), null))

    @Test fun goesBelowAFieldAtTheTop() = assertEquals(StepAsideMove(200, false, true, "field"),
        stepAside(keyboard(0), screen, Box(0, 100, 1000, 200), null))

    @Test fun largeFieldFallsBackToTheCaret() = assertEquals(StepAsideMove(400, true, true, "caret"),
        stepAside(keyboard(900), screen, Box(0, 100, 1000, 1900), Box(0, 1000, 1000, 1040)))

    @Test fun largeFieldWithUncoveredCaretDoesNotFit() = assertEquals(false,
        stepAside(keyboard(900), screen, Box(0, 100, 1000, 1900), Box(0, 150, 1000, 190))!!.fits)

    @Test fun keepsALineAroundTheCaretIfThereIsNoField() = assertEquals(StepAsideMove(240, false, true, "caret"),
        stepAside(keyboard(0), screen, null, Box(0, 180, 1000, 210)))
}
