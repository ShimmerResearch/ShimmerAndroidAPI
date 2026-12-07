package com.shimmerresearch.bluetooth;

import static org.junit.Assert.*;

import android.content.Context;
import android.os.Handler;

import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import org.junit.After;
import org.junit.Test;

import com.shimmerresearch.android.Shimmer;
import com.shimmerresearch.bluetooth.ShimmerBluetooth.BT_CRC_MODE;
import com.shimmerresearch.bluetooth.ShimmerBluetooth.BT_STATE;
import com.shimmerresearch.comms.wiredProtocol.ShimmerCrc;
import com.shimmerresearch.driver.ShimmerObject;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.FW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails.HW_ID;
import com.shimmerresearch.driverUtilities.ShimmerVerObject;
import com.shimmerresearch.driverUtilities.UtilShimmer;

/**
 * DEV-1695: Android puts a Bluetooth Classic link into sniff mode once the phone
 * has written nothing to it for 5 s, and data arriving from the unit does not
 * count. An RN4678 accepts sniff and holds the unit's data for up to about 0.9 s
 * each time, so a stream to a phone lost samples every 5.5 s or so. While
 * streaming, Shimmer now writes to the unit every 2 s to keep the link active:
 * <ul>
 * <li>DUMMY_COMMAND, where the firmware consumes it with no reply: Shimmer3
 * LogAndStream v1.00.013 and later, and Shimmer3R v1.00.046 and later. Shimmer3R
 * had this since October 2025, started with each stream.</li>
 * <li>GET_STATUS_COMMAND on earlier LogAndStream firmware, which ACKs
 * DUMMY_COMMAND. A stray ACK while streaming would complete whatever SET command
 * was in flight.</li>
 * </ul>
 * No hardware: each tick of the keep-alive is called directly, and the link is in
 * memory, as in AAPI_00003.
 */
public class AAPI_00010_StreamingKeepAliveTest {

	/** Bytes after the DATA_PACKET byte: a 3-byte timestamp and three 2-byte channels */
	private static final int PACKET_SIZE = 9;

	private static final byte DUMMY_COMMAND = (byte) 0xB5;

	/** Status byte 0: an SD card is in, and the device is streaming and has its clock set */
	private static final byte STATUS_STREAMING = 0x20|0x10|0x04|0x02;

	/** A Shimmer whose Bluetooth link is in memory */
	private static class QueueShimmer extends Shimmer {
		final Deque<Byte> rx = new ArrayDeque<Byte>();
		final ByteArrayOutputStream tx = new ByteArrayOutputStream();
		int bytesSkipped = 0;

		QueueShimmer() {
			super((Handler) null, (Context) null);
			mIsInitialised = true;
		}

		void queue(byte[] bytes) {
			for(byte b:bytes){
				rx.add(b);
			}
		}

		void tick() {
			streamingKeepAliveTick();
		}

		boolean keepAliveRunning() {
			return isPingTaskRunning();
		}

		/** What the IO thread does on each pass while streaming */
		void ioThreadPass() {
			processWhileStreaming();
		}

		synchronized byte[] written() {
			return tx.toByteArray();
		}

		@Override
		protected int availableBytes() {
			return rx.size();
		}

		@Override
		protected byte[] readBytes(int numberofBytes) {
			assertTrue("read " + numberofBytes + " bytes but only " + rx.size() + " had arrived", numberofBytes<=rx.size());
			byte[] bytes = new byte[numberofBytes];
			for(int i=0;i<numberofBytes;i++){
				bytes[i] = rx.poll();
			}
			return bytes;
		}

		@Override
		protected synchronized void writeBytes(byte[] data) {
			tx.write(data, 0, data.length);
		}

		@Override
		protected void discardFirstBufferByte() {
			bytesSkipped++;
			super.discardFirstBufferByte();
		}

		@Override
		protected void discardBufferBytesToNextPacket() {
			int sizeBefore = mByteArrayOutputStream.size();
			super.discardBufferBytesToNextPacket();
			bytesSkipped += sizeBefore-mByteArrayOutputStream.size();
		}
	}

	private final List<QueueShimmer> mDevices = new ArrayList<QueueShimmer>();

	@After
	public void stopKeepAlives() {
		for(QueueShimmer device:mDevices){
			device.stopPingTask();
			device.stopTimerCheckForAckOrResp();
		}
	}

	/** A unit part way through streaming PACKET_SIZE-byte packets */
	private QueueShimmer streaming(int hwId, int fwId, int major, int minor, int internal, BT_CRC_MODE crcMode) {
		QueueShimmer device = new QueueShimmer();
		mDevices.add(device);
		device.setShimmerVersionObjectAndCreateSensorMap(new ShimmerVerObject(hwId, fwId, major, minor, internal));
		device.setPacketSize(PACKET_SIZE);
		device.setCurrentBtCommsCrcMode(crcMode);
		device.setBluetoothRadioState(BT_STATE.STREAMING);
		device.mUseProcessingThread = true;
		return device;
	}

	private QueueShimmer streaming(int hwId, int major, int minor, int internal) {
		return streaming(hwId, FW_ID.LOGANDSTREAM, major, minor, internal, BT_CRC_MODE.OFF);
	}

	private static String hex(byte[] bytes) {
		return UtilShimmer.bytesToHexStringWithSpacesFormatted(bytes);
	}

	private static void assertWritten(QueueShimmer device, byte... expected) {
		assertEquals("written to the unit", hex(expected), hex(device.written()));
	}

	private static byte[] withCrc(byte[] frame, BT_CRC_MODE crcMode) {
		byte[] crc = ShimmerCrc.shimmerUartCrcCalc(frame, frame.length);
		byte[] framed = Arrays.copyOf(frame, frame.length+crcMode.getNumCrcBytes());
		System.arraycopy(crc, 0, framed, frame.length, crcMode.getNumCrcBytes());
		return framed;
	}

	private static byte[] dataPacket(int i, BT_CRC_MODE crcMode) {
		byte[] frame = new byte[] {ShimmerObject.DATA_PACKET, (byte) (0x10*i), 0x00, 0x01, (byte) 0xFF, 0x07, 0x3C, 0x08, 0x3F, 0x09};
		return withCrc(frame, crcMode);
	}

	/** [ACK][INSTREAM_CMD_RESPONSE][STATUS_RESPONSE][status bytes], as many as the firmware sends */
	private static byte[] statusReply(int numStatusBytes, BT_CRC_MODE crcMode) {
		byte[] frame = new byte[3+numStatusBytes];
		frame[0] = ShimmerObject.ACK_COMMAND_PROCESSED;
		frame[1] = ShimmerObject.INSTREAM_CMD_RESPONSE;
		frame[2] = ShimmerObject.STATUS_RESPONSE;
		frame[3] = STATUS_STREAMING;
		return withCrc(frame, crcMode);
	}

	/** Hands the bytes to the streaming parser one at a time, one IO thread pass per byte */
	private static void receive(QueueShimmer device, byte[]... frames) {
		for(byte[] frame:frames){
			for(byte b:frame){
				device.queue(new byte[] {b});
				device.ioThreadPass();
			}
		}
	}

	private static int packetsParsed(QueueShimmer device) {
		ShimmerBluetooth parser = device;
		return parser.mABQPacketByeArray.size();
	}

	@Test
	public void silentDummyCommandWhereTheFirmwareConsumesIt() {
		int[][] versions = {
				{HW_ID.SHIMMER_3, 1, 0, 13},
				{HW_ID.SHIMMER_3, 1, 1, 14},
				{HW_ID.SHIMMER_3R, 1, 0, 46},
				{HW_ID.SHIMMER_3R, 1, 1, 7},
		};
		for(int[] v:versions){
			QueueShimmer device = streaming(v[0], v[1], v[2], v[3]);
			device.tick();
			device.tick();
			assertWritten(device, DUMMY_COMMAND, DUMMY_COMMAND);
			assertTrue("nothing is queued", device.getListofInstructions().isEmpty());
		}
	}

	@Test
	public void getStatusOnEarlierLogAndStream() {
		int[][] versions = {
				{HW_ID.SHIMMER_3, 0, 16, 0},
				{HW_ID.SHIMMER_3, 1, 0, 12},
				{HW_ID.SHIMMER_3R, 1, 0, 45},
		};
		for(int[] v:versions){
			QueueShimmer device = streaming(v[0], v[1], v[2], v[3]);
			device.tick();
			assertWritten(device, ShimmerObject.GET_STATUS_COMMAND);
			assertTrue("written straight out, not queued", device.getListofInstructions().isEmpty());
		}
	}

	/** A queued command in flight has just written to the link, so that tick sends nothing */
	@Test
	public void getStatusWaitsForAQueuedCommandInFlight() {
		QueueShimmer device = streaming(HW_ID.SHIMMER_3, 1, 0, 12);
		device.mWaitForAck = true;
		device.tick();
		assertWritten(device);
		device.mWaitForAck = false;
		device.mWaitForResponse = true;
		device.tick();
		assertWritten(device);
		device.mWaitForResponse = false;
		device.tick();
		assertWritten(device, ShimmerObject.GET_STATUS_COMMAND);
	}

	/**
	 * The reply to a keep-alive GET_STATUS parses wherever it lands: right at the
	 * start of the buffer, which Shimmer accepts only for a reply it awaits, or
	 * after a data packet. A second request before the first reply is back awaits
	 * no second reply, so a reply that never comes cannot leave one awaited for
	 * good, and a late one still parses after a data packet.
	 */
	@Test
	public void keepAliveStatusRepliesParse() {
		for(BT_CRC_MODE crcMode:BT_CRC_MODE.values()){
			for(int[] v:new int[][] {{HW_ID.SHIMMER_3, 1, 0, 12, 1}, {HW_ID.SHIMMER_3R, 1, 0, 45, 2}}){
				String run = crcMode + ", hardware " + v[0] + ": ";
				QueueShimmer device = streaming(v[0], FW_ID.LOGANDSTREAM, v[1], v[2], v[3], crcMode);
				int numStatusBytes = v[4];

				device.tick();
				receive(device, statusReply(numStatusBytes, crcMode), dataPacket(1, crcMode), dataPacket(2, crcMode));
				device.tick();
				device.tick();
				receive(device, dataPacket(3, crcMode), statusReply(numStatusBytes, crcMode), dataPacket(4, crcMode),
						statusReply(numStatusBytes, crcMode), dataPacket(5, crcMode), dataPacket(6, crcMode));

				assertEquals(run + "bytes skipped to find the next frame", 0, device.bytesSkipped);
				// The last packet waits for the start of the next frame
				assertEquals(run + "data packets parsed", 5, packetsParsed(device));
				assertTrue(run + "no command queued", device.getListofInstructions().isEmpty());
				assertTrue(run + "still streaming", device.isStreaming());
			}
		}
	}

	@Test
	public void nothingOnceTheStreamHasStopped() {
		QueueShimmer device = streaming(HW_ID.SHIMMER_3, 1, 1, 14);
		device.setBluetoothRadioState(BT_STATE.CONNECTED);
		device.tick();
		assertWritten(device);
	}

	@Test
	public void nothingOnOtherFirmware() {
		QueueShimmer device = streaming(HW_ID.SHIMMER_3, FW_ID.BTSTREAM, 0, 8, 1, BT_CRC_MODE.OFF);
		device.startPingTask();
		assertFalse("BtStream gets no keep-alive", device.keepAliveRunning());
		device.tick();
		assertWritten(device);
	}

	@Test
	public void periodSetting() {
		QueueShimmer device = streaming(HW_ID.SHIMMER_3, 1, 1, 14);
		assertEquals(Shimmer.DEFAULT_STREAMING_KEEP_ALIVE_PERIOD_MS, device.getStreamingKeepAlivePeriodMs());
		assertEquals(2000, Shimmer.DEFAULT_STREAMING_KEEP_ALIVE_PERIOD_MS);

		device.setStreamingKeepAlivePeriodMs(0);
		device.startPingTask();
		assertFalse("a period of 0 turns it off", device.keepAliveRunning());

		try {
			device.setStreamingKeepAlivePeriodMs(-1);
			fail("a negative period is refused");
		}
		catch(IllegalArgumentException e){
			// expected
		}
		assertEquals(0, device.getStreamingKeepAlivePeriodMs());
	}

	/** It runs at its period while streaming, and stops with the stream and with stop() */
	@Test
	public void runsWhileStreaming() throws Exception {
		QueueShimmer device = streaming(HW_ID.SHIMMER_3, 1, 1, 14);
		device.setStreamingKeepAlivePeriodMs(20);
		device.startPingTask();
		assertTrue(device.keepAliveRunning());
		waitForWrites(device, 3);

		// The stream stops: the next tick stops the keep-alive
		device.setBluetoothRadioState(BT_STATE.CONNECTED);
		waitForStop(device);
		int written = device.written().length;
		Thread.sleep(100);
		assertEquals("nothing written once stopped", written, device.written().length);

		// A new stream starts it again; stop() stops it
		device.setBluetoothRadioState(BT_STATE.STREAMING);
		device.startPingTask();
		waitForWrites(device, written+2);
		device.stop();
		assertFalse("stop() stops it", device.keepAliveRunning());

		// A period change while streaming takes effect straight away
		QueueShimmer other = streaming(HW_ID.SHIMMER_3R, 1, 1, 7);
		other.setStreamingKeepAlivePeriodMs(60000);
		other.startPingTask();
		other.setStreamingKeepAlivePeriodMs(20);
		waitForWrites(other, 2);
		other.setStreamingKeepAlivePeriodMs(0);
		assertFalse("turned off while streaming", other.keepAliveRunning());
	}

	private static void waitForWrites(QueueShimmer device, int n) throws InterruptedException {
		long end = System.currentTimeMillis()+5000;
		while(device.written().length<n && System.currentTimeMillis()<end){
			Thread.sleep(5);
		}
		assertTrue("at least " + n + " keep-alive writes, got " + device.written().length, device.written().length>=n);
	}

	private static void waitForStop(QueueShimmer device) throws InterruptedException {
		long end = System.currentTimeMillis()+5000;
		while(device.keepAliveRunning() && System.currentTimeMillis()<end){
			Thread.sleep(5);
		}
		assertFalse("the keep-alive stopped itself", device.keepAliveRunning());
	}
}
