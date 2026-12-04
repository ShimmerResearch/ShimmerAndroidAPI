package com.shimmerresearch.android.guiUtilities;

import static org.junit.Assert.*;

import android.content.Context;
import android.os.Handler;

import org.junit.Test;

import com.shimmerresearch.android.Shimmer;
import com.shimmerresearch.android.guiUtilities.EventChannelSettings.StartStop;
import com.shimmerresearch.driver.shimmer2r3.ButtonLogMode;
import com.shimmerresearch.driverUtilities.ExpansionBoardDetails;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.FW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.HW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.HW_ID_SR_CODES;
import com.shimmerresearch.driverUtilities.ShimmerVerObject;

/**
 * DEV-1675: the rules ShimmerCapture offers the event channel's settings by, the same as
 * Consensys's Configure panel (ConsensysApps EventMarkerSettings, DEV-1457 and DEV-1671): which
 * Shimmers get them, the byte each choice writes, and the choices that cannot go together.
 * <p>
 * No hardware.
 */
public class AAPI_00010_EventChannelSettingsTest {

	/** A Shimmer as the driver holds it, with no link: the probe's answer is set by hand */
	private static class TestShimmer extends Shimmer {
		private static final long serialVersionUID = 1L;

		TestShimmer(ShimmerVerObject svo) {
			super((Handler) null, (Context) null);
			setShimmerVersionObjectAndCreateSensorMap(svo);
		}

		void probeAnswered(Boolean hasEventChannel) {
			setEventChannelSupported(hasEventChannel);
		}
	}

	private static TestShimmer shimmer3r(int major, int minor, int internal) {
		return new TestShimmer(new ShimmerVerObject(HW_ID.SHIMMER_3R, FW_ID.LOGANDSTREAM, major, minor, internal));
	}

	private static TestShimmer shimmer3(int major, int minor, int internal) {
		return new TestShimmer(new ShimmerVerObject(HW_ID.SHIMMER_3, FW_ID.LOGANDSTREAM, major, minor, internal));
	}

	// ---------- Which Shimmers get the settings ----------

	@Test
	public void unprobedByVersion() {
		assertFalse("Shimmer3R v1.01.025", EventChannelSettings.hasEventChannel(shimmer3r(1, 1, 25)));
		assertTrue("Shimmer3R v1.01.026", EventChannelSettings.hasEventChannel(shimmer3r(1, 1, 26)));
		assertFalse("Shimmer3 v1.01.009", EventChannelSettings.hasEventChannel(shimmer3(1, 1, 9)));
		assertTrue("Shimmer3 v1.01.010", EventChannelSettings.hasEventChannel(shimmer3(1, 1, 10)));
	}

	/** The builds before a release report the release before them, so the probe's answer wins */
	@Test
	public void theProbeWins() {
		TestShimmer beforeTheRelease = shimmer3r(1, 1, 25);
		beforeTheRelease.probeAnswered(true);
		assertTrue(EventChannelSettings.hasEventChannel(beforeTheRelease));

		TestShimmer refused = shimmer3r(1, 1, 26);
		refused.probeAnswered(false);
		assertFalse(EventChannelSettings.hasEventChannel(refused));
	}

	@Test
	public void notAShimmerObject() {
		assertFalse(EventChannelSettings.hasEventChannel(null));
	}

	// ---------- When the dialog opens and writes ----------

	@Test
	public void whyNotNow() {
		assertNotNull("no device selected", EventChannelSettings.whyNotNow(null));
		assertTrue("firmware without the event channel", EventChannelSettings.whyNotNow(shimmer3r(1, 1, 25)).contains("firmware"));

		TestShimmer shimmer = shimmer3r(1, 1, 26);
		assertNull("connected and idle", EventChannelSettings.whyNotNow(shimmer));

		shimmer.setIsStreaming(true);
		assertEquals("Stop streaming first.", EventChannelSettings.whyNotNow(shimmer));
		shimmer.setIsStreaming(false);

		shimmer.setIsSDLogging(true);
		assertEquals("Stop SD logging first.", EventChannelSettings.whyNotNow(shimmer));
		shimmer.setIsSDLogging(false);
		assertNull(EventChannelSettings.whyNotNow(shimmer));
	}

	/** SR48-6-0 has neither a TTL input nor button edges to record */
	@Test
	public void boardWithoutTtlInput() {
		TestShimmer sr48_6_0 = shimmer3r(1, 1, 26);
		sr48_6_0.setExpansionBoardDetails(new ExpansionBoardDetails(HW_ID_SR_CODES.EXP_BRD_GSR_UNIFIED, 6, 0));
		assertFalse(EventChannelSettings.isTtlInputSupported(sr48_6_0));
		assertFalse(EventChannelSettings.isButtonPressRecordingSupported(sr48_6_0));

		TestShimmer other = shimmer3r(1, 1, 26);
		other.setExpansionBoardDetails(new ExpansionBoardDetails(HW_ID_SR_CODES.EXP_BRD_GSR_UNIFIED, 7, 0));
		assertTrue(EventChannelSettings.isTtlInputSupported(other));
		assertTrue(EventChannelSettings.isButtonPressRecordingSupported(other));
	}

	// ---------- Bluetooth Only ----------

	@Test
	public void bluetoothOnlyNeedsACommandThatCanStartLogging() {
		TestShimmer shimmer = shimmer3r(1, 1, 26);
		assertTrue(EventChannelSettings.isBluetoothOnlyAllowed(shimmer));

		shimmer.setSyncWhenLogging(true);
		assertFalse("SD sync on: the firmware refuses every command but the sync one", EventChannelSettings.isBluetoothOnlyAllowed(shimmer));

		shimmer.setSyncWhenLogging(false);
		shimmer.setDisableBluetooth(true);
		assertFalse("Bluetooth off", EventChannelSettings.isBluetoothOnlyAllowed(shimmer));
	}

	// ---------- The byte each choice writes ----------

	@Test
	public void bytes() {
		assertEquals(0x02, EventChannelSettings.byteFor(StartStop.BUTTON_SINGLE_PRESS, false, false));
		assertEquals(0x03, EventChannelSettings.byteFor(StartStop.BUTTON_DOUBLE_PRESS, false, false));
		assertEquals(0x04, EventChannelSettings.byteFor(StartStop.BUTTON_DOUBLE_PRESS, true, false));
		assertEquals(0x09, EventChannelSettings.byteFor(StartStop.UNDOCK, false, false));
		assertEquals(0x0D, EventChannelSettings.byteFor(StartStop.UNDOCK, true, false));
		assertEquals(0x01, EventChannelSettings.byteFor(StartStop.BLUETOOTH_ONLY, false, false));
		assertEquals(0x05, EventChannelSettings.byteFor(StartStop.BLUETOOTH_ONLY, true, false));
		assertEquals(0x21, EventChannelSettings.byteFor(StartStop.BLUETOOTH_ONLY, false, true));
		assertEquals("a single press can't record its presses", 0x02, EventChannelSettings.byteFor(StartStop.BUTTON_SINGLE_PRESS, true, false));
	}

	/** mDurance: the button no longer starts or stops logging */
	@Test
	public void buttonDisabled() {
		TestShimmer shimmer = shimmer3r(1, 1, 26);
		EventChannelSettings.apply(shimmer, StartStop.BLUETOOTH_ONLY, false, false);
		assertEquals(ButtonLogMode.BUTTON_MODE_DISABLED, shimmer.getButtonMode());
		assertEquals(ButtonLogMode.LOG_TRIGGERS_HOST, shimmer.getLogTriggers());
		assertTrue("byte 217's userButtonEnable stays on, so older hosts don't read an undock start", shimmer.isButtonStart());
	}

	/** NeuroSmart: a double press starts and stops logging, and every press is an event marker */
	@Test
	public void doublePressWithPresses() {
		TestShimmer shimmer = shimmer3r(1, 1, 26);
		EventChannelSettings.apply(shimmer, StartStop.BUTTON_DOUBLE_PRESS, true, false);
		assertEquals(ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED, shimmer.getButtonMode());
		assertEquals(ButtonLogMode.LOG_TRIGGERS_HOST, shimmer.getLogTriggers());
	}

	// ---------- Read back ----------

	@Test
	public void everyChoiceReadsBack() {
		for(StartStop startStop:new StartStop[] {StartStop.BUTTON_SINGLE_PRESS, StartStop.BUTTON_DOUBLE_PRESS, StartStop.UNDOCK, StartStop.BLUETOOTH_ONLY}) {
			for(boolean presses:new boolean[] {false, true}) {
				for(boolean ttl:new boolean[] {false, true}) {
					TestShimmer shimmer = shimmer3r(1, 1, 26);
					EventChannelSettings.apply(shimmer, startStop, presses, ttl);
					String what = startStop + ", presses " + presses + ", TTL " + ttl;
					assertEquals(what, startStop, EventChannelSettings.startStopOf(shimmer));
					assertEquals(what, EventChannelSettings.buttonPressesAfter(startStop, presses), EventChannelSettings.isRecordingButtonPresses(shimmer));
					assertEquals(what, ttl, EventChannelSettings.isRecordingTtlInput(shimmer));
				}
			}
		}
	}

	/** Logging turned off, which the dialog doesn't offer, reads as OTHER, and the toggles leave it off */
	@Test
	public void loggingOffStays() {
		TestShimmer shimmer = shimmer3r(1, 1, 26);
		shimmer.setButtonLogMode(ButtonLogMode.BUTTON_MODE_DISABLED, ButtonLogMode.LOG_TRIGGERS_NONE, false);
		assertEquals(StartStop.OTHER, EventChannelSettings.startStopOf(shimmer));

		EventChannelSettings.apply(shimmer, StartStop.OTHER, true, true);
		assertEquals(StartStop.OTHER, EventChannelSettings.startStopOf(shimmer));
		assertTrue(EventChannelSettings.isRecordingButtonPresses(shimmer));
		assertTrue(EventChannelSettings.isRecordingTtlInput(shimmer));
	}

	/** Firmware without the byte: legacy, and userButtonEnable decides, as it always has */
	@Test
	public void legacyByUserButtonEnable() {
		TestShimmer shimmer = shimmer3r(1, 1, 26);
		shimmer.setButtonLogMode(ButtonLogMode.BUTTON_MODE_LEGACY, ButtonLogMode.LOG_TRIGGERS_HOST, false);
		shimmer.setButtonStart(true);
		assertEquals(StartStop.BUTTON_SINGLE_PRESS, EventChannelSettings.startStopOf(shimmer));
		shimmer.setButtonStart(false);
		assertEquals(StartStop.UNDOCK, EventChannelSettings.startStopOf(shimmer));
	}

	// ---------- Choices that can't go together ----------

	@Test
	public void singlePressCannotRecordItsPresses() {
		assertEquals(StartStop.BLUETOOTH_ONLY, EventChannelSettings.allowed(StartStop.BUTTON_SINGLE_PRESS, true, true));
		assertEquals("Bluetooth Only not allowed", StartStop.UNDOCK, EventChannelSettings.allowed(StartStop.BUTTON_SINGLE_PRESS, true, false));
		assertEquals(StartStop.BUTTON_SINGLE_PRESS, EventChannelSettings.allowed(StartStop.BUTTON_SINGLE_PRESS, false, true));
		assertFalse("choosing a single press turns the presses off", EventChannelSettings.buttonPressesAfter(StartStop.BUTTON_SINGLE_PRESS, true));
	}

	@Test
	public void doublePressCanRecordItsPresses() {
		assertEquals(StartStop.BUTTON_DOUBLE_PRESS, EventChannelSettings.allowed(StartStop.BUTTON_DOUBLE_PRESS, true, true));
		assertTrue(EventChannelSettings.buttonPressesAfter(StartStop.BUTTON_DOUBLE_PRESS, true));
	}

	@Test
	public void bluetoothOnlyMovesToUndockWhereNotAllowed() {
		assertEquals(StartStop.UNDOCK, EventChannelSettings.allowed(StartStop.BLUETOOTH_ONLY, false, false));
		assertEquals(StartStop.BLUETOOTH_ONLY, EventChannelSettings.allowed(StartStop.BLUETOOTH_ONLY, false, true));
		assertEquals(StartStop.UNDOCK, EventChannelSettings.allowed(StartStop.UNDOCK, true, false));
	}
}
