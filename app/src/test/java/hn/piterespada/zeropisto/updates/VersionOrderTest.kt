package hn.piterespada.zeropisto.updates
import org.junit.Assert.*
import org.junit.Test
class VersionOrderTest{
    @Test fun versions(){assertTrue(VersionOrder.newer("v0.10.0","0.9.9"));assertFalse(VersionOrder.newer("v0.3.0","0.3.0"));assertFalse(VersionOrder.newer("v0.2.0","0.3.0"));assertFalse(VersionOrder.newer("v0.4.0-beta","0.3.0"))}
}
