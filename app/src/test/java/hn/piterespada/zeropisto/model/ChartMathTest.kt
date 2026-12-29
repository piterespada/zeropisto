package hn.piterespada.zeropisto.model
import org.junit.Assert.*
import org.junit.Test
class ChartMathTest {
    @Test fun sectors() {
        val values=listOf(25L,25L,25L,25L)
        assertEquals(0,ChartMath.hit(70f,-70f,100f,30f,values))
        assertEquals(1,ChartMath.hit(70f,70f,100f,30f,values))
        assertEquals(2,ChartMath.hit(-70f,70f,100f,30f,values))
        assertEquals(3,ChartMath.hit(-70f,-70f,100f,30f,values))
        assertNull(ChartMath.hit(0f,0f,100f,30f,values))
        assertNull(ChartMath.hit(0f,-100f,100f,30f,values))
        assertNull(ChartMath.hit(90f,90f,100f,30f,values))
    }
    @Test fun noSpending(){assertNull(ChartMath.hit(70f,-70f,100f,30f,listOf(0L,0L)))}
}
