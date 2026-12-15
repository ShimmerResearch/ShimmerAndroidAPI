package com.shimmerresearch.android.guiUtilities;

import com.shimmerresearch.driver.ShimmerDevice;
import com.shimmerresearch.driver.ShimmerObject;
import com.shimmerresearch.driver.shimmer2r3.ButtonLogMode;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.FW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.HW_ID;

/**
 * The event channel's settings as an app offers them (DEV-1675), on top of the driver's
 * configuration byte 232 (DEV-971): a Start/Stop choice and two toggles, Button Presses and TTL
 * Input. No Android UI here, so the rules can be tested without a phone. They match Consensys's
 * Configure panel.
 * <ul>
 * <li><b>Button, single press:</b> a press starts and stops logging (button mode 2). It cannot
 * also record its presses.</li>
 * <li><b>Button, double press:</b> a double press starts and stops logging (button mode 3), and
 * with Button Presses on, every press is recorded too (button mode 4).</li>
 * <li><b>Undock:</b> leaving the dock starts logging (log triggers 1). The button only records its
 * presses, or does nothing.</li>
 * <li><b>Bluetooth only:</b> only a Bluetooth command starts logging (log triggers 0). The button
 * only records its presses, or does nothing. Not offered where no Bluetooth command could start
 * logging: Bluetooth is off, or SD sync is on, where the firmware refuses every command but the
 * sync one.</li>
 * <li><b>TTL Input:</b> the input's edges are recorded (bit 5), with any Start/Stop choice.</li>
 * </ul>
 * Left out, though the firmware has them: a button start paired with an undock start (log
 * triggers 1 with button mode 2, 3 or 4), and logging turned off (log triggers 2). A Shimmer set
 * to either keeps it until the user chooses otherwise: a button choice keeps the undock start
 * ({@link #isAlsoStartingOnUndock}), the two toggles leave logging off, and
 * {@link #noteOnOpening} is what the app tells the user about it.
 * A Bluetooth command starts and stops logging with every choice; the choice is what else does.
 * Setting the byte also holds userButtonEnable (byte 217 bit 5) at the choice's nearest
 * equivalent, which the driver does, so older hosts read it right.
 * <p>
 * To set it from an app, as ShimmerCapture does:
 * <pre>
 * ShimmerObject clone = (ShimmerObject) device.deepClone();
 * EventChannelSettings.apply(clone, StartStop.BUTTON_DOUBLE_PRESS, true, false);
 * AssembleShimmerConfig.generateSingleShimmerConfig(clone, COMMUNICATION_TYPE.BLUETOOTH);
 * bluetoothManager.configureShimmer(clone);
 * </pre>
 */
public final class EventChannelSettings {

	/** What starts and stops SD logging, besides a Bluetooth command */
	public enum StartStop {
		BUTTON_SINGLE_PRESS,
		BUTTON_DOUBLE_PRESS,
		UNDOCK,
		BLUETOOTH_ONLY,
		/** Logging turned off, which an app here does not offer */
		OTHER
	}

	/** The first Shimmer3R LogAndStream release with the event channel */
	private static final int[] FIRST_SHIMMER3R_VERSION = {1, 1, 26};
	/** The first Shimmer3 LogAndStream release with the event channel */
	private static final int[] FIRST_SHIMMER3_VERSION = {1, 1, 10};

	private EventChannelSettings() {
	}

	/**
	 * Whether a Shimmer has the event channel, and with it byte 232: it answered the driver's probe
	 * during its connect sequence, or, not yet asked, it is a Shimmer3R on LogAndStream v1.01.026
	 * or later or a Shimmer3 on v1.01.010 or later. The probe's answer wins either way: the builds
	 * before a release report the release before them.
	 */
	public static boolean hasEventChannel(ShimmerDevice device) {
		if(!(device instanceof ShimmerObject)) {
			return false;
		}
		Boolean probed = ((ShimmerObject) device).isEventChannelSupported();
		if(probed!=null) {
			return probed;
		}
		return device.isThisVerCompatibleWith(HW_ID.SHIMMER_3R, FW_ID.LOGANDSTREAM,
				FIRST_SHIMMER3R_VERSION[0], FIRST_SHIMMER3R_VERSION[1], FIRST_SHIMMER3R_VERSION[2])
				|| device.isThisVerCompatibleWith(HW_ID.SHIMMER_3, FW_ID.LOGANDSTREAM,
						FIRST_SHIMMER3_VERSION[0], FIRST_SHIMMER3_VERSION[1], FIRST_SHIMMER3_VERSION[2]);
	}

	/**
	 * Why the settings can't be changed on this Shimmer now, for the app to show, or null if they
	 * can. A configuration is written only to a Shimmer that is neither streaming nor logging to its
	 * SD card, as Consensys does.
	 */
	public static String whyNotNow(ShimmerDevice device) {
		if(device==null) {
			return "Select a connected Shimmer first.";
		}
		if(!hasEventChannel(device)) {
			return "This Shimmer's firmware has no Start/Stop and Event Markers settings. They need Shimmer3R LogAndStream v1.01.026 or later, or Shimmer3 LogAndStream v1.01.010 or later.";
		}
		if(device.isStreaming()) {
			return "Stop streaming first.";
		}
		if(device.isSDLogging()) {
			return "Stop SD logging first.";
		}
		return null;
	}

	/** Whether the board has a TTL input to record: every one but SR48-6-0 */
	public static boolean isTtlInputSupported(ShimmerObject shimmer) {
		return ButtonLogMode.isTtlInputSupported(shimmer.getHardwareVersion(), shimmer.getExpansionBoardDetails());
	}

	/** Whether the board can record the button's presses: every one but SR48-6-0 */
	public static boolean isButtonPressRecordingSupported(ShimmerObject shimmer) {
		return ButtonLogMode.isButtonEdgeRecordingSupported(shimmer.getHardwareVersion(), shimmer.getExpansionBoardDetails());
	}

	/**
	 * Whether Bluetooth Only can be offered: a Bluetooth command can start logging. Not with
	 * Bluetooth off (SD Log Recording Only), nor with SD sync on, where the firmware refuses every
	 * Bluetooth command except the sync one.
	 */
	public static boolean isBluetoothOnlyAllowed(ShimmerObject shimmer) {
		return !shimmer.isDisableBluetooth() && !shimmer.isSyncWhenLogging();
	}

	/**
	 * Whether the Shimmer pairs a button start with an undock start: a press, or a double press,
	 * starts and stops logging, and so does leaving the dock (byte 232 0x0A, 0x0B and 0x0C, each
	 * with or without the TTL input). There is no choice for the pairing. It reads as its button
	 * choice, and a button choice keeps the undock start ({@link #apply}).
	 */
	public static boolean isAlsoStartingOnUndock(ShimmerObject shimmer) {
		return isButtonChoice(startStopOf(shimmer))
				&& ButtonLogMode.getLogTriggers(shimmer.getButtonLogModeCorrected())==ButtonLogMode.LOG_TRIGGERS_HOST_OR_UNDOCK;
	}

	private static boolean isButtonChoice(StartStop startStop) {
		return startStop==StartStop.BUTTON_SINGLE_PRESS || startStop==StartStop.BUTTON_DOUBLE_PRESS;
	}

	/**
	 * What to tell the user when the settings open on a Shimmer whose own setting they cannot show
	 * as it is, or null where they can:
	 * <ul>
	 * <li>logging is off, so no choice is selected, and choosing one turns it back on;</li>
	 * <li>it is set to Bluetooth Only where that is no longer allowed, so Undock is selected
	 * instead ({@link #allowed});</li>
	 * <li>its button start is paired with an undock start, which a button choice keeps.</li>
	 * </ul>
	 */
	public static String noteOnOpening(ShimmerObject shimmer) {
		StartStop startStop = startStopOf(shimmer);
		if(startStop==StartStop.OTHER) {
			return "SD logging is off on this Shimmer. Choosing an option below turns it back on.";
		}
		if(startStop==StartStop.BLUETOOTH_ONLY && !isBluetoothOnlyAllowed(shimmer)) {
			return "This Shimmer is set to Bluetooth only, which cannot start logging with SD sync on or Bluetooth off. Undock is selected instead, and OK writes it.";
		}
		if(isAlsoStartingOnUndock(shimmer)) {
			return "This Shimmer also starts logging when it leaves the dock. A button choice keeps that. Undock or Bluetooth only replaces it.";
		}
		return null;
	}

	/** The Start/Stop choice a Shimmer's byte 232 amounts to, as the firmware will act on it */
	public static StartStop startStopOf(ShimmerObject shimmer) {
		int value = shimmer.getButtonLogModeCorrected();
		int buttonMode = value & ButtonLogMode.MASK_BUTTON_MODE;
		if(buttonMode==ButtonLogMode.BUTTON_MODE_LEGACY) {
			// userButtonEnable decides, as it always has
			return shimmer.isButtonStart() ? StartStop.BUTTON_SINGLE_PRESS : StartStop.UNDOCK;
		}
		if(ButtonLogMode.isLoggingDisabled(value)) {
			return StartStop.OTHER;
		}
		if(buttonMode==ButtonLogMode.BUTTON_MODE_SINGLE_PRESS) {
			return StartStop.BUTTON_SINGLE_PRESS;
		}
		if(buttonMode==ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS || buttonMode==ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED) {
			return StartStop.BUTTON_DOUBLE_PRESS;
		}
		return ButtonLogMode.getLogTriggers(value)==ButtonLogMode.LOG_TRIGGERS_HOST_OR_UNDOCK ? StartStop.UNDOCK : StartStop.BLUETOOTH_ONLY;
	}

	/** Whether the button's presses are recorded as event markers */
	public static boolean isRecordingButtonPresses(ShimmerObject shimmer) {
		return ButtonLogMode.isRecordingButtonPresses(shimmer.getButtonLogModeCorrected());
	}

	/** Whether the TTL input's edges are recorded */
	public static boolean isRecordingTtlInput(ShimmerObject shimmer) {
		return shimmer.isTtlInputEnabled();
	}

	/**
	 * Where Start/Stop goes when it cannot stay: a single press while the button records its
	 * presses moves to Bluetooth Only, or to Undock where Bluetooth Only is not allowed, and
	 * Bluetooth Only where it is not allowed moves to Undock. Undock always works. Otherwise the
	 * choice as it is. A double press can record its presses, so it stays.
	 */
	public static StartStop allowed(StartStop startStop, boolean buttonPresses, boolean bluetoothOnlyAllowed) {
		return allowed(startStop, buttonPresses, bluetoothOnlyAllowed, false);
	}

	/**
	 * As {@link #allowed(StartStop, boolean, boolean)}, for a Shimmer whose button start is paired
	 * with an undock start ({@link #isAlsoStartingOnUndock}): a single press that gives way to its
	 * presses being recorded moves to Undock, where leaving the dock already starts logging,
	 * not to Bluetooth Only, which would drop that start.
	 */
	public static StartStop allowed(StartStop startStop, boolean buttonPresses, boolean bluetoothOnlyAllowed, boolean alsoStartingOnUndock) {
		if(startStop==StartStop.BUTTON_SINGLE_PRESS && buttonPresses) {
			return bluetoothOnlyAllowed && !alsoStartingOnUndock ? StartStop.BLUETOOTH_ONLY : StartStop.UNDOCK;
		}
		if(startStop==StartStop.BLUETOOTH_ONLY && !bluetoothOnlyAllowed) {
			return StartStop.UNDOCK;
		}
		return startStop;
	}

	/** Button Presses after a Start/Stop choice: a single press turns them off, the other choices leave them */
	public static boolean buttonPressesAfter(StartStop chosen, boolean buttonPresses) {
		return chosen!=StartStop.BUTTON_SINGLE_PRESS && buttonPresses;
	}

	/** Byte 232's button mode for a choice */
	static int buttonModeFor(StartStop startStop, boolean buttonPresses) {
		switch(startStop) {
			case BUTTON_SINGLE_PRESS:
				return ButtonLogMode.BUTTON_MODE_SINGLE_PRESS;
			case BUTTON_DOUBLE_PRESS:
				return buttonPresses ? ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED : ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS;
			default:
				return buttonPresses ? ButtonLogMode.BUTTON_MODE_RECORDED : ButtonLogMode.BUTTON_MODE_DISABLED;
		}
	}

	/** Byte 232's log triggers for a choice: only Undock adds one */
	static int logTriggersFor(StartStop startStop) {
		return startStop==StartStop.UNDOCK ? ButtonLogMode.LOG_TRIGGERS_HOST_OR_UNDOCK : ButtonLogMode.LOG_TRIGGERS_HOST;
	}

	/**
	 * Byte 232 for a choice, as the firmware keeps it, on a Shimmer with no undock start to keep
	 * ({@link #apply} keeps one). A single press with Button Presses is not a choice
	 * ({@link #allowed}): the presses are dropped.
	 */
	public static int byteFor(StartStop startStop, boolean buttonPresses, boolean ttlInput) {
		return ButtonLogMode.encode(buttonModeFor(startStop, buttonPresses), logTriggersFor(startStop), ttlInput);
	}

	/**
	 * Sets a choice on a Shimmer, normally a clone that is then written to the device. OTHER keeps
	 * the Shimmer's own log triggers (logging off) and sets only the button mode and the TTL input.
	 * A button choice keeps an undock start the Shimmer pairs with its button start
	 * ({@link #isAlsoStartingOnUndock}), so opening the settings and pressing OK, or changing only
	 * a toggle, never drops it. Undock and Bluetooth Only replace it.
	 */
	public static void apply(ShimmerObject shimmer, StartStop startStop, boolean buttonPresses, boolean ttlInput) {
		if(startStop==StartStop.OTHER) {
			shimmer.setButtonMode(buttonPresses ? ButtonLogMode.BUTTON_MODE_RECORDED : ButtonLogMode.BUTTON_MODE_DISABLED);
			shimmer.setTtlInputEnabled(ttlInput);
			return;
		}
		int logTriggers = logTriggersFor(startStop);
		if(isButtonChoice(startStop) && isAlsoStartingOnUndock(shimmer)) {
			logTriggers = ButtonLogMode.LOG_TRIGGERS_HOST_OR_UNDOCK;
		}
		shimmer.setButtonLogMode(buttonModeFor(startStop, buttonPresses), logTriggers, ttlInput);
	}
}
