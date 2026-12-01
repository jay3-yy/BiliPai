package com.android.purebilibili.core.player.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BluetoothAudioExperiencePolicyTest {

    @Test
    fun safeGainResetsOnlyWhenEnteringHeadphoneWithBoostActive() {
        val speaker = AudioOutputDeviceInfo.SPEAKER
        val a2dp = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP, "AirPods Pro")
        val leAudio = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_LE_AUDIO, "Galaxy Buds")

        assertTrue(
            shouldResetAmplificationForRouteTransition(
                previous = speaker,
                current = a2dp,
                currentAmplification = 2.0f,
                safeGainEnabled = true,
            )
        )
        assertFalse(
            shouldResetAmplificationForRouteTransition(
                previous = speaker,
                current = a2dp,
                currentAmplification = 1.0f,
                safeGainEnabled = true,
            )
        )
        assertTrue(
            shouldResetAmplificationForRouteTransition(
                previous = a2dp,
                current = leAudio,
                currentAmplification = 2.0f,
                safeGainEnabled = true,
            )
        )
        assertFalse(
            shouldResetAmplificationForRouteTransition(
                previous = speaker,
                current = a2dp,
                currentAmplification = 2.0f,
                safeGainEnabled = false,
            )
        )
    }

    @Test
    fun disconnectRewindConsumesOnlyForThePausedMediaAndPlayer() {
        val tracker = BluetoothDisconnectRewindTracker(windowMs = 60_000L)
        val player = Any()
        val headset = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP)
        tracker.onRouteChanged(headset, 8_000L)
        tracker.onRouteChanged(AudioOutputDeviceInfo.SPEAKER, 9_500L)
        tracker.onNoisyPause(player, "episode-a", 10_000L)
        assertTrue(tracker.consumeIfWithinWindow(player, "episode-a", 25_000L))
        assertFalse(tracker.consumeIfWithinWindow(player, "episode-a", 26_000L))

        tracker.onRouteChanged(headset, 29_000L)
        tracker.onNoisyPause(player, "episode-a", 30_000L)
        assertFalse(tracker.consumeIfWithinWindow(player, "episode-b", 31_000L))
        tracker.onNoisyPause(player, "episode-a", 32_000L)
        assertFalse(tracker.consumeIfWithinWindow(Any(), "episode-a", 33_000L))
        tracker.onNoisyPause(player, "episode-a", 34_000L)
        assertFalse(tracker.consumeIfWithinWindow(player, "episode-a", 100_000L))
    }

    @Test
    fun disconnectRewindRequiresABluetoothNoisyPause() {
        val tracker = BluetoothDisconnectRewindTracker()
        val player = Any()
        tracker.onRouteChanged(AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP), 8_000L)
        tracker.onRouteChanged(AudioOutputDeviceInfo.SPEAKER, 9_000L)
        assertFalse(tracker.consumeIfWithinWindow(player, "episode", 10_000L))
        tracker.onNoisyPause(player, "episode", 20_000L)
        assertFalse(tracker.consumeIfWithinWindow(player, "episode", 21_000L))
    }

    @Test
    fun disconnectRewindPositionSkipsLiveAndVeryStart() {
        assertNull(resolveDisconnectRewindPositionMs(currentPositionMs = 20_000L, isLiveMode = true))
        assertNull(resolveDisconnectRewindPositionMs(currentPositionMs = 1_500L, isLiveMode = false))
        assertEquals(
            17_500L,
            resolveDisconnectRewindPositionMs(currentPositionMs = 20_000L, isLiveMode = false),
        )
    }

    @Test
    fun mediaButtonBehaviorAdaptsBetweenQueueAndSeek() {
        assertEquals(
            BluetoothNavigationAction.NEXT_ITEM,
            resolveBluetoothNavigationAction(
                isNext = true,
                behavior = BluetoothMediaButtonBehavior.QUEUE_TRACK,
                hasQueueNavigation = false,
                isLiveMode = false,
            ),
        )
        assertEquals(
            BluetoothNavigationAction.SEEK_FORWARD_15S,
            resolveBluetoothNavigationAction(
                isNext = true,
                behavior = BluetoothMediaButtonBehavior.SMART_VIDEO_SEEK,
                hasQueueNavigation = false,
                isLiveMode = false,
            ),
        )
        assertEquals(
            BluetoothNavigationAction.NEXT_ITEM,
            resolveBluetoothNavigationAction(
                isNext = true,
                behavior = BluetoothMediaButtonBehavior.SMART_VIDEO_SEEK,
                hasQueueNavigation = true,
                isLiveMode = false,
            ),
        )
        assertEquals(
            BluetoothNavigationAction.SEEK_BACKWARD_15S,
            resolveBluetoothNavigationAction(
                isNext = false,
                behavior = BluetoothMediaButtonBehavior.SEEK_15S,
                hasQueueNavigation = true,
                isLiveMode = false,
            ),
        )
        assertEquals(
            BluetoothNavigationAction.NEXT_ITEM,
            resolveBluetoothNavigationAction(
                isNext = true,
                behavior = BluetoothMediaButtonBehavior.SEEK_15S,
                hasQueueNavigation = false,
                isLiveMode = true,
            ),
        )
    }

    @Test
    fun monoAudioDisablesHardwareOffloadAndCommutePresetRoundTrips() {
        assertTrue(shouldEnableBackgroundAudioOffload(1.0f, PlayerAudioEffectPreset.OFF, 1.0f, monoAudioEnabled = false))
        assertFalse(shouldEnableBackgroundAudioOffload(1.0f, PlayerAudioEffectPreset.OFF, 1.0f, monoAudioEnabled = true))
        assertEquals(
            PlayerAudioEffectPreset.COMMUTE_VOICE,
            PlayerAudioEffectPreset.fromStorageKey(PlayerAudioEffectPreset.COMMUTE_VOICE.storageKey),
        )
    }

    @Test
    fun scoToMediaRecoveryAndDeviceProfileKeyWorkAsExpected() {
        val sco = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_SCO, "WH-1000XM5")
        val a2dp = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP, "WH-1000XM5")
        val speaker = AudioOutputDeviceInfo.SPEAKER

        assertTrue(isScoToMediaRecovery(sco, a2dp))
        assertFalse(isScoToMediaRecovery(speaker, a2dp))
        assertTrue(isBluetoothDisconnectTransition(a2dp, speaker))
        assertEquals("bt_wh_1000xm5", a2dp.profileStorageKey())
        assertEquals("speaker", speaker.profileStorageKey())
    }

    @Test
    fun devicesWithTheSameNameKeepSeparateProfiles() {
        val first = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP, "Headphones", 2, "device-a")
        val second = first.copy(deviceId = 3, address = "device-b")
        assertNotEquals(first.profileStorageKey(), second.profileStorageKey())
        assertEquals(first.profileStorageKey(), first.copy(deviceId = 4).profileStorageKey())
        assertNull(AudioOutputDeviceInfo.UNKNOWN.profileStorageKey())
    }

    @Test
    fun avSyncOffsetAdjustsVideoSchedulingInBothDirections() {
        assertEquals(850_000L, adjustVideoPresentationPositionUs(1_000_000L, -150))
        assertEquals(1_100_000L, adjustVideoPresentationPositionUs(1_000_000L, 100))
        assertEquals(700_000L, adjustVideoPresentationPositionUs(1_000_000L, -450))
        assertEquals(1_000_000L, adjustVideoPresentationPositionUs(1_000_000L, 0))
    }

    @Test
    fun ambientNoiseAutoPausesOnlyWhenLeavingHeadphoneRoute() {
        val a2dp = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP, "AirPods Pro")
        val wired = AudioOutputDeviceInfo(AudioOutputRouteKind.WIRED_HEADSET)
        val speaker = AudioOutputDeviceInfo.SPEAKER

        assertTrue(shouldPauseAmbientNoiseOnRouteTransition(a2dp, speaker))
        assertTrue(shouldPauseAmbientNoiseOnRouteTransition(wired, speaker))
        assertFalse(shouldPauseAmbientNoiseOnRouteTransition(speaker, a2dp))
        assertFalse(shouldPauseAmbientNoiseOnRouteTransition(a2dp, wired))
    }

    @Test
    fun routeAwareAudioQualityUpgradesOnHeadphoneAndSavesBandwidthOnSpeaker() {
        val a2dp = AudioOutputDeviceInfo(AudioOutputRouteKind.BLUETOOTH_A2DP, "AirPods Pro")
        val speaker = AudioOutputDeviceInfo.SPEAKER

        assertEquals(
            30251,
            resolveRouteAwareAudioQualityPreference(
                requestedAudioQuality = -1,
                outputDevice = a2dp,
                headphoneHiResPolicyEnabled = true,
            ),
        )
        assertEquals(
            -1,
            resolveRouteAwareAudioQualityPreference(
                requestedAudioQuality = 30251,
                outputDevice = speaker,
                headphoneHiResPolicyEnabled = true,
            ),
        )
        assertEquals(
            -1,
            resolveRouteAwareAudioQualityPreference(
                requestedAudioQuality = 30250,
                outputDevice = speaker,
                headphoneHiResPolicyEnabled = true,
            ),
        )
        assertEquals(
            30251,
            resolveRouteAwareAudioQualityPreference(
                requestedAudioQuality = 30251,
                outputDevice = speaker,
                headphoneHiResPolicyEnabled = false,
            ),
        )
    }
}
