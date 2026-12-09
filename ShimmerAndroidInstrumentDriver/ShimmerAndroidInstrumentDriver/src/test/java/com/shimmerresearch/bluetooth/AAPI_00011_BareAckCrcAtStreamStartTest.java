package com.shimmerresearch.bluetooth;

import static org.junit.Assert.*;

import android.content.Context;
import android.os.Handler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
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
 * DEV-1697: with a Bluetooth link CRC on, the firmware appends it to every reply,
 * a bare ACK included, so START_STREAMING_COMMAND is answered FF F4 65 (FF F4
 * with a 1-byte CRC). The driver's IO thread read the ACK while not streaming
 * and never its CRC: the CRC went only because the next pass read one byte if
 * one was there and cleared the rest. The ACK starts the stream, so a CRC byte
 * that arrived late reached Shimmer's stream parser at the start of its buffer.
 * The Android HIL's streamRest failed on it on 7 Dec 2026: a Shimmer3 (B8B6,
 * LogAndStream v1.01.014) over Classic, CRC 2, the buffer starting [0x65 0x00 ...]
 * with "Packet syncing problem" logged. When stream data came in the same read as
 * the ACK, that clear threw the data away.
 * <p>
 * The fix is the driver's (ShimmerBluetooth reads the ACK's CRC before it
 * processes the ACK, API_00060), and Shimmer uses the driver's IO thread
 * unchanged, so this passes once the driver pin includes it. Until then it is
 * skipped, not failed (see driverReadsTheAckCrc), so CI stays green on the old
 * pin and the test turns itself on with the bump. It runs that IO
 * thread over an in-memory link whose reads block for bytes not yet arrived, as
 * Shimmer's readFully does. The test sends the start of the reply, waits until
 * the IO thread has taken it, then sends the rest, so the reply is split across
 * reads exactly where the test says. It lives in this package because mIOThread
 * and the parser's packet queue are ShimmerBluetooth's.
 */
public class AAPI_00011_BareAckCrcAtStreamStartTest {

	/** Bytes after the DATA_PACKET byte: a 3-byte timestamp and three 2-byte channels */
	private static final int PACKET_SIZE = 9;

	private static final byte ACK = ShimmerObject.ACK_COMMAND_PROCESSED;

	/** How long a read waits for bytes that have not arrived before it gives up, as a lost link would */
	private static final long READ_TIMEOUT_MS = 3000;

	/** A Shimmer3 whose Bluetooth link is in memory, answering what it is sent as LogAndStream firmware does */
	private static class LinkShimmer extends Shimmer {
		private final Object mLock = new Object();
		private final Deque<Byte> mRx = new ArrayDeque<Byte>();
		final List<byte[]> written = Collections.synchronizedList(new ArrayList<byte[]>());
		/** The link CRC the firmware appends to every reply: 0, 1 or 2 bytes */
		volatile int crcBytes;
		/** What START_STREAMING_COMMAND gets at once. The rest is the test's to send. */
		volatile byte[] startReply = new byte[0];
		final CountDownLatch startSent = new CountDownLatch(1);
		/** A read is blocked for bytes that have not arrived */
		volatile boolean readWaiting;
		final AtomicInteger bytesSkipped = new AtomicInteger();

		LinkShimmer() {
			super((Handler) null, (Context) null);
		}

		/** Adds the bytes as one burst: a read sees all of them or none */
		void queue(byte[] bytes) {
			synchronized(mLock){
				for(byte b:bytes){
					mRx.add(b);
				}
				mLock.notifyAll();
			}
		}

		boolean isRxEmpty() {
			synchronized(mLock){
				return mRx.isEmpty();
			}
		}

		byte[] answer(byte[] command) {
			byte op = command[0];
			if(op==ShimmerObject.START_STREAMING_COMMAND){
				startSent.countDown();
				return startReply;
			}
			if(op==ShimmerObject.GET_RWC_COMMAND){
				// startStreaming() reads the clock first: [ACK][RWC_RESPONSE][8 bytes of ticks]
				byte[] rwc = new byte[10];
				rwc[0] = ACK;
				rwc[1] = ShimmerObject.RWC_RESPONSE;
				return withCrc(rwc, crcBytes);
			}
			// Every other command here is a SET, which the firmware acknowledges
			return withCrc(new byte[] {ACK}, crcBytes);
		}

		@Override
		protected boolean bytesAvailableToBeRead() {
			return availableBytes()>0;
		}

		@Override
		protected int availableBytes() {
			synchronized(mLock){
				return mRx.size();
			}
		}

		/** Blocks until the bytes have arrived, as Shimmer's readFully does */
		@Override
		protected byte[] readBytes(int numberofBytes) {
			synchronized(mLock){
				long end = System.currentTimeMillis()+READ_TIMEOUT_MS;
				while(mRx.size()<numberofBytes){
					long left = end-System.currentTimeMillis();
					if(left<=0){
						readWaiting = false;
						return null;
					}
					readWaiting = true;
					try {
						mLock.wait(left);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
						readWaiting = false;
						return null;
					}
				}
				readWaiting = false;
				byte[] bytes = new byte[numberofBytes];
				for(int i=0;i<numberofBytes;i++){
					bytes[i] = mRx.poll();
				}
				return bytes;
			}
		}

		@Override
		protected byte readByte() {
			byte[] b = readBytes(1);
			return b==null ? 0 : b[0];
		}

		@Override
		protected void writeBytes(byte[] data) {
			written.add(data.clone());
			byte[] reply = answer(data.clone());
			if(reply.length>0){
				queue(reply);
			}
		}

		@Override
		protected void discardFirstBufferByte() {
			bytesSkipped.incrementAndGet();
			super.discardFirstBufferByte();
		}

		@Override
		protected void discardBufferBytesToNextPacket() {
			int sizeBefore = mByteArrayOutputStream.size();
			super.discardBufferBytesToNextPacket();
			bytesSkipped.addAndGet(sizeBefore-mByteArrayOutputStream.size());
		}
	}

	private LinkShimmer mDevice;

	@After
	public void tearDown() {
		if(mDevice!=null){
			if(mDevice.mIOThread!=null){
				mDevice.mIOThread.stop = true;
				mDevice.mIOThread.interrupt();
			}
			mDevice.stopTimerCheckForAckOrResp();
			mDevice.stopTimerReadStatus();
		}
	}

	/**
	 * Skips the test on a driver without the fix. The pinned driver at the time of
	 * writing, 0.11.13_beta, fails all four cases; the fix adds
	 * ShimmerBluetooth.readBareAckCrcFromPort, so its presence marks a driver that
	 * should pass. Remove this once the pin includes the fix.
	 */
	@Before
	public void driverReadsTheAckCrc() {
		boolean fixed;
		try {
			ShimmerBluetooth.class.getDeclaredMethod("readBareAckCrcFromPort", byte.class);
			fixed = true;
		} catch (NoSuchMethodException e) {
			fixed = false;
		}
		Assume.assumeTrue("the driver pin does not yet read a bare ACK's CRC (DEV-1697, Shimmer-Java-Android-API#373)", fixed);
	}

	/** An initialised, idle Shimmer3 on LogAndStream v1.01.014, as B8B6, with its IO thread running */
	private void idleShimmer3(BT_CRC_MODE crcMode) {
		mDevice = new LinkShimmer();
		mDevice.crcBytes = crcMode.getNumCrcBytes();
		mDevice.setShimmerVersionObjectAndCreateSensorMap(new ShimmerVerObject(HW_ID.SHIMMER_3, FW_ID.LOGANDSTREAM, 1, 1, 14));
		mDevice.setCurrentBtCommsCrcMode(crcMode);
		mDevice.setIsInitialised(true);
		mDevice.setBluetoothRadioState(BT_STATE.CONNECTED);
		// Queue each parsed packet rather than build an ObjectCluster from it
		mDevice.mUseProcessingThread = true;
		mDevice.mIOThread = mDevice.new IOThread();
		mDevice.mIOThread.start();
	}

	private static boolean waitFor(long timeoutMs, java.util.function.BooleanSupplier done) throws InterruptedException {
		long end = System.currentTimeMillis()+timeoutMs;
		while(!done.getAsBoolean() && System.currentTimeMillis()<end){
			Thread.sleep(1);
		}
		return done.getAsBoolean();
	}

	/**
	 * Starts streaming and answers START_STREAMING_COMMAND with firstRead. Once
	 * the IO thread has taken all of it, or is blocked for more, sends secondRead.
	 */
	private void startStreaming(byte[] firstRead, byte[] secondRead) throws Exception {
		mDevice.startReply = firstRead;
		mDevice.startStreaming();
		mDevice.setPacketSize(PACKET_SIZE);
		assertTrue("START_STREAMING was sent", mDevice.startSent.await(5, TimeUnit.SECONDS));
		if(secondRead.length>0){
			assertTrue("the IO thread took the first read", waitFor(3000,
					() -> mDevice.readWaiting || (mDevice.isRxEmpty() && mDevice.isStreaming())));
			mDevice.queue(secondRead);
		}
	}

	/** Has a 0x00 and a 0xFF in it, which a resync would take for the start of a frame */
	private static byte[] payload(int i) {
		return new byte[] {(byte) (0x10*i), 0x00, 0x01, (byte) 0xFF, 0x07, 0x3C, 0x08, 0x3F, 0x09};
	}

	private static byte[] dataPacket(byte[] payload, int crcBytes) {
		byte[] frame = new byte[1+payload.length];
		frame[0] = ShimmerObject.DATA_PACKET;
		System.arraycopy(payload, 0, frame, 1, payload.length);
		return withCrc(frame, crcBytes);
	}

	/** Three data packets, then the start of the fourth, which the parser needs to take the third */
	private static byte[] threePackets(int crcBytes) {
		return concat(dataPacket(payload(1), crcBytes), dataPacket(payload(2), crcBytes),
				dataPacket(payload(3), crcBytes), new byte[] {ShimmerObject.DATA_PACKET});
	}

	/** The frame followed by the link CRC over all of it, low byte first */
	private static byte[] withCrc(byte[] frame, int crcBytes) {
		byte[] crc = ShimmerCrc.shimmerUartCrcCalc(frame, frame.length);
		byte[] framed = Arrays.copyOf(frame, frame.length+crcBytes);
		System.arraycopy(crc, 0, framed, frame.length, crcBytes);
		return framed;
	}

	/** The reply to START_STREAMING_COMMAND: a bare ACK and its CRC */
	private static byte[] bareAck(int crcBytes) {
		return withCrc(new byte[] {ACK}, crcBytes);
	}

	private static byte[] concat(byte[]... chunks) {
		int n = 0;
		for(byte[] c:chunks){
			n += c.length;
		}
		byte[] out = new byte[n];
		int at = 0;
		for(byte[] c:chunks){
			System.arraycopy(c, 0, out, at, c.length);
			at += c.length;
		}
		return out;
	}

	private List<String> parsedPackets() {
		List<String> parsed = new ArrayList<String>();
		// Package-private, so Shimmer does not inherit it
		ShimmerBluetooth parser = mDevice;
		for(RawBytePacketWithPCTimeStamp packet:parser.mABQPacketByeArray){
			parsed.add(UtilShimmer.bytesToHexStringWithSpacesFormatted(packet.mDataArray));
		}
		return parsed;
	}

	/** Every packet parsed, once and in order, with no byte thrown away on the way */
	private void assertCleanStreamStart() throws InterruptedException {
		List<String> expected = Arrays.asList(UtilShimmer.bytesToHexStringWithSpacesFormatted(payload(1)),
				UtilShimmer.bytesToHexStringWithSpacesFormatted(payload(2)),
				UtilShimmer.bytesToHexStringWithSpacesFormatted(payload(3)));
		waitFor(3000, () -> parsedPackets().size()>=expected.size());
		assertTrue("streaming", mDevice.isStreaming());
		assertEquals("every data packet is parsed, once and in order", expected, parsedPackets());
		assertEquals("the stream parser skipped no byte: no CRC byte reached it", 0, mDevice.bytesSkipped.get());
	}

	/** As on B8B6: FF F4 arrive together, and 65 comes in the next read with the first packets */
	@Test
	public void aTwoByteCrcSplitAfterItsFirstByteStaysOutOfTheStream() throws Exception {
		idleShimmer3(BT_CRC_MODE.TWO_BYTE_CRC);
		byte[] ack = bareAck(2);
		startStreaming(Arrays.copyOf(ack, 2), concat(new byte[] {ack[2]}, threePackets(2)));
		assertCleanStreamStart();
	}

	@Test
	public void aTwoByteCrcInTheReadAfterItsAckStaysOutOfTheStream() throws Exception {
		idleShimmer3(BT_CRC_MODE.TWO_BYTE_CRC);
		byte[] ack = bareAck(2);
		startStreaming(new byte[] {ACK}, concat(Arrays.copyOfRange(ack, 1, 3), threePackets(2)));
		assertCleanStreamStart();
	}

	@Test
	public void aOneByteCrcInTheReadAfterItsAckStaysOutOfTheStream() throws Exception {
		idleShimmer3(BT_CRC_MODE.ONE_BYTE_CRC);
		byte[] ack = bareAck(1);
		startStreaming(new byte[] {ACK}, concat(new byte[] {ack[1]}, threePackets(1)));
		assertCleanStreamStart();
	}

	/** The ACK, its CRC and the first packets in one read: none of the packets is cleared away */
	@Test
	public void packetsThatArriveWithTheAckAreKept() throws Exception {
		idleShimmer3(BT_CRC_MODE.TWO_BYTE_CRC);
		startStreaming(concat(bareAck(2), threePackets(2)), new byte[0]);
		assertCleanStreamStart();
	}
}
