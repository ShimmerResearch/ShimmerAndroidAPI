package com.shimmerresearch.bluetooth;

import static org.junit.Assert.*;

import android.content.Context;
import android.os.Handler;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Test;

import com.shimmerresearch.android.Shimmer;
import com.shimmerresearch.androidradiodriver.Shimmer3BLEAndroid;
import com.shimmerresearch.driver.Configuration.COMMUNICATION_TYPE;
import com.shimmerresearch.driver.ShimmerObject;
import com.shimmerresearch.driver.shimmer2r3.ButtonLogMode;
import com.shimmerresearch.driverUtilities.AssembleShimmerConfig;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.FW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.HW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerObject;

/**
 * DEV-1675: the event channel's configuration, byte 232 (DEV-971), reaches a Shimmer from the
 * Android API the way every other setting does: set it on a clone, assemble the clone's
 * configuration, and configure the device from it.
 * <pre>
 * ShimmerDevice clone = device.deepClone();
 * ((ShimmerObject) clone).setButtonLogMode(buttonMode, logTriggers, ttlInputEnabled);
 * AssembleShimmerConfig.generateSingleShimmerConfig(clone, COMMUNICATION_TYPE.BLUETOOTH);
 * bluetoothManager.configureShimmer(clone);
 * </pre>
 * Both Android devices write a configuration as an InfoMem image (SET_INFOMEM_COMMAND), Shimmer
 * over Bluetooth Classic and Shimmer3BLEAndroid over BLE, so byte 232 goes with it. Each case here
 * rebuilds the image from the queued writes and reads byte 232 back.
 * <p>
 * No hardware: the commands are read off the instruction queue, before the IO thread would send them.
 */
public class AAPI_00009_ButtonLogModeConfigWriteTest {

	/** The first Shimmer3R LogAndStream release with the event channel */
	private static final ShimmerVerObject SHIMMER3R_V1_01_026 = new ShimmerVerObject(HW_ID.SHIMMER_3R, FW_ID.LOGANDSTREAM, 1, 1, 26);
	/** The first Shimmer3 LogAndStream release with the event channel */
	private static final ShimmerVerObject SHIMMER3_V1_01_010 = new ShimmerVerObject(HW_ID.SHIMMER_3, FW_ID.LOGANDSTREAM, 1, 1, 10);

	/** A Shimmer over Bluetooth Classic, as it is after its connect sequence answered the event channel probe */
	private static class ClassicShimmer extends Shimmer {
		private static final long serialVersionUID = 1L;

		ClassicShimmer() {
			super((Handler) null, (Context) null);
		}

		/** The probe's ACK, as ShimmerBluetooth sets it when the connect sequence's SET_FEATURE is answered */
		void eventChannelProbeAcked() {
			setEventChannelSupported(true);
		}
	}

	/** The same over BLE */
	private static class BleShimmer extends Shimmer3BLEAndroid {
		private static final long serialVersionUID = 1L;

		BleShimmer() {
			super("E7:47:AA:7D:2F:31");
		}

		void eventChannelProbeAcked() {
			setEventChannelSupported(true);
		}
	}

	private final List<ShimmerBluetooth> mDevices = new ArrayList<ShimmerBluetooth>();

	@After
	public void stopAckTimers() {
		for(ShimmerBluetooth device:mDevices){
			device.stopTimerCheckForAckOrResp();
		}
	}

	private ClassicShimmer classic(ShimmerVerObject svo) {
		ClassicShimmer device = new ClassicShimmer();
		device.setShimmerVersionObjectAndCreateSensorMap(svo);
		device.eventChannelProbeAcked();
		mDevices.add(device);
		return device;
	}

	private BleShimmer ble(ShimmerVerObject svo) {
		BleShimmer device = new BleShimmer();
		device.setShimmerVersionObjectAndCreateSensorMap(svo);
		device.eventChannelProbeAcked();
		mDevices.add(device);
		return device;
	}

	/**
	 * What an app does: sets byte 232's three fields on a clone, assembles the clone's configuration
	 * and configures the device from it. ShimmerBluetoothManagerAndroid.configureShimmer() calls
	 * configureFromClone() on its own thread; here it is called directly.
	 */
	private static void configure(ShimmerBluetooth device, int buttonMode, int logTriggers, boolean ttlInput) throws Exception {
		ShimmerObject clone = (ShimmerObject) device.deepClone();
		assertNotNull("deepClone", clone);
		clone.setButtonLogMode(buttonMode, logTriggers, ttlInput);
		AssembleShimmerConfig.generateSingleShimmerConfig(clone, COMMUNICATION_TYPE.BLUETOOTH);
		device.getListofInstructions().clear();
		device.configureFromClone(clone);
	}

	/**
	 * Byte 232 as the queued SET_INFOMEM_COMMAND writes put it: each is
	 * [command][length][address low][address high][bytes], the address counted from InfoMem D.
	 *
	 * @return the byte, or -1 if no write covers it
	 */
	private static int writtenByte232(ShimmerBluetooth device) {
		int base = device.getConfigByteLayout().MSP430_5XX_INFOMEM_D_ADDRESS;
		int found = -1;
		int writes = 0;
		for(byte[] instruction:device.getListofInstructions()){
			if(instruction==null || instruction.length<4 || instruction[0]!=ShimmerObject.SET_INFOMEM_COMMAND){
				continue;
			}
			writes++;
			int length = instruction[1]&0xFF;
			int address = ((instruction[2]&0xFF) | ((instruction[3]&0xFF)<<8)) - base;
			assertEquals("length field of a write at " + address, length, instruction.length-4);
			int index = ButtonLogMode.CONFIG_BYTE_INDEX - address;
			if(index>=0 && index<length){
				found = instruction[4+index]&0xFF;
			}
		}
		assertTrue("the configuration is written as an InfoMem image", writes>0);
		return found;
	}

	private void assertWritten(ShimmerBluetooth device, int buttonMode, int logTriggers, boolean ttlInput, int expected) throws Exception {
		configure(device, buttonMode, logTriggers, ttlInput);
		assertEquals(String.format("byte 232 for button mode %d, log triggers %d, TTL %b", buttonMode, logTriggers, ttlInput),
				expected, writtenByte232(device));
	}

	// ---------- The two customer cases, over Classic ----------

	/** The button no longer starts or stops logging; only a Bluetooth command does */
	@Test
	public void buttonDisabledOverClassic() throws Exception {
		assertWritten(classic(SHIMMER3R_V1_01_026), ButtonLogMode.BUTTON_MODE_DISABLED, ButtonLogMode.LOG_TRIGGERS_HOST, false, 0x01);
	}

	/** A double press starts and stops logging, and every press is recorded as an event marker */
	@Test
	public void doublePressWithPressesRecordedOverClassic() throws Exception {
		assertWritten(classic(SHIMMER3R_V1_01_026), ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED, ButtonLogMode.LOG_TRIGGERS_HOST, false, 0x04);
	}

	// ---------- The other fields ----------

	@Test
	public void undockStartsLoggingAndTtlInputOverClassic() throws Exception {
		assertWritten(classic(SHIMMER3R_V1_01_026), ButtonLogMode.BUTTON_MODE_RECORDED, ButtonLogMode.LOG_TRIGGERS_HOST_OR_UNDOCK, true, 0x2D);
	}

	@Test
	public void singlePressOverClassic() throws Exception {
		assertWritten(classic(SHIMMER3R_V1_01_026), ButtonLogMode.BUTTON_MODE_SINGLE_PRESS, ButtonLogMode.LOG_TRIGGERS_HOST, false, 0x02);
	}

	/** A Shimmer3 on its first release with the event channel takes the same byte */
	@Test
	public void shimmer3OverClassic() throws Exception {
		assertWritten(classic(SHIMMER3_V1_01_010), ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS, ButtonLogMode.LOG_TRIGGERS_HOST, false, 0x03);
	}

	// ---------- Over BLE ----------

	@Test
	public void buttonDisabledOverBle() throws Exception {
		assertWritten(ble(SHIMMER3R_V1_01_026), ButtonLogMode.BUTTON_MODE_DISABLED, ButtonLogMode.LOG_TRIGGERS_HOST, false, 0x01);
	}

	@Test
	public void doublePressWithPressesRecordedOverBle() throws Exception {
		assertWritten(ble(SHIMMER3R_V1_01_026), ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED, ButtonLogMode.LOG_TRIGGERS_HOST, false, 0x04);
	}

	@Test
	public void shimmer3OverBle() throws Exception {
		assertWritten(ble(SHIMMER3_V1_01_010), ButtonLogMode.BUTTON_MODE_DISABLED, ButtonLogMode.LOG_TRIGGERS_HOST, true, 0x21);
	}

	// ---------- Read back ----------

	/** The clone reads back what was set, as the firmware will act on it */
	@Test
	public void theCloneReadsBackTheFields() throws Exception {
		ShimmerObject clone = (ShimmerObject) classic(SHIMMER3R_V1_01_026).deepClone();
		clone.setButtonLogMode(ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED, ButtonLogMode.LOG_TRIGGERS_HOST, true);
		assertEquals(ButtonLogMode.BUTTON_MODE_DOUBLE_PRESS_RECORDED, clone.getButtonMode());
		assertEquals(ButtonLogMode.LOG_TRIGGERS_HOST, clone.getLogTriggers());
		assertTrue(clone.isTtlInputEnabled());
		assertEquals(Boolean.TRUE, clone.isEventChannelSupported());
	}
}
