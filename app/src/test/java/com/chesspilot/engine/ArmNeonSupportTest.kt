package com.chesspilot.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class ArmNeonSupportTest {
    @Test
    fun reportsNeonWhenArmCpuFeatureListContainsNeon() {
        val cpuInfo = "Processor : ARMv7 Processor\nFeatures : swp half thumb fastmult vfp edsp neon vfpv3 tls\n"
        assertEquals(true, armNeonSupportFromCpuInfo(cpuInfo))
    }

    @Test
    fun reportsAsimdAsNeonEquivalentForArm64FeatureLists() {
        val cpuInfo = "Processor : AArch64 Processor\nFeatures : fp asimd evtstrm aes pmull sha1\n"
        assertEquals(true, armNeonSupportFromCpuInfo(cpuInfo))
    }

    @Test
    fun reportsNoNeonWhenFeatureListDoesNotContainIt() {
        val cpuInfo = "Processor : ARMv7 Processor\nFeatures : swp half thumb fastmult vfp vfpv3\n"
        assertEquals(false, armNeonSupportFromCpuInfo(cpuInfo))
    }

    @Test
    fun returnsUnknownWhenFeatureListIsUnavailable() {
        assertEquals(null, armNeonSupportFromCpuInfo("Processor : ARMv7 Processor\nHardware : Example\n"))
    }
}
