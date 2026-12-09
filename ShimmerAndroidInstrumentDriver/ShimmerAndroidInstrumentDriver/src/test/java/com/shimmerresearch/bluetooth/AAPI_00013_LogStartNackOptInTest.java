package com.shimmerresearch.bluetooth;

import static org.junit.Assert.*;

import android.content.Context;
import android.os.Handler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Test;

import com.shimmerresearch.android.Shimmer;
import com.shimmerresearch.bluetooth.ShimmerBluetooth.SHIMMER_FEATURE;
import com.shimmerresearch.comms.wiredProtocol.ShimmerCrc;
import com.shimmerresearch.driver.ShimmerObject;

/**
 * DEV-1701: the firmware NACKs a log start it cannot carry out (DEV-1431) only
 * for a host that opts in, with SET_FEATURE (0xB7) and FEATURE_LOG_START_NACK
 * (4), and only for that connection. The driver's connect sequence sends
 * {@code [0xB7][4][1]} to firmware with SET_FEATURE (Shimmer3R LogAndStream
 * v1.00.052 and later, Shimmer3 v1.00.017 and later), right after the link CRC.
 * <p>
 * Shimmer overrides much of the driver's streaming path and writes some reads
 * straight to the socket, but not the connect sequence: connected() calls the
 * driver's initialize(), and the opt-in is queued like any other command and
 * goes out through Shimmer.writeBytes(). This checks that it does, and that a
 * NACK of it (firmware with SET_FEATURE but not this feature) is an answer: the
 * sequence carries on and the app is not told a command was refused.
 * <p>
 * No hardware: the driver's IO thread runs over an in-memory link that answers
 * the start of the connect sequence as a Shimmer3R on v1.00.052 does.
 */
public class AAPI_00013_LogStartNackOptInTest {

	private static final byte FEATURE_LOG_START_NACK = (byte) SHIMMER_FEATURE.LOG_START_NACK.ordinal();

	/** A Shimmer whose Bluetooth link is in memory and answers like a Shimmer3R on LogAndStream v1.00.052 */
	private static class LinkShimmer extends Shimmer {
		final LinkedBlockingDeque<Byte> rx = new LinkedBlockingDeque<Byte>();
		/** Every command written, in order */
		final List<byte[]> written = Collections.synchronizedList(new ArrayList<byte[]>());
		final List<Byte> commandsRefused = Collections.synchronizedList(new ArrayList<Byte>());
		/** How the firmware answers FEATURE_LOG_START_NACK */
		final byte logStartNackAnswer;
		/** The link CRC's length once SET_CRC_COMMAND turned it on: a bare ACK or NACK then carries its CRC */
		volatile int crcBytes = 0;
		volatile boolean connectionLost = false;

		LinkShimmer(byte logStartNackAnswer) {
			super((Handler) null, (Context) null);
			this.logStartNackAnswer = logStartNackAnswer;
		}

		void startIoThread() {
			mIOThread = new IOThread();
			mIOThread.start();
		}

		void connectSequence() {
			initialize();
		}

		private void reply(byte... bytes) {
			for(byte b:bytes){
				rx.add(b);
			}
		}

		private void bareReply(byte ackOrNack) {
			reply(ackOrNack);
			byte[] crc = ShimmerCrc.shimmerUartCrcCalc(new byte[] {ackOrNack}, 1);
			for(int i=0;i<crcBytes;i++){
				reply(crc[i]);
			}
		}

		@Override
		protected void writeBytes(byte[] data) {
			written.add(data.clone());
			byte command = data[0];
			if(command==ShimmerObject.GET_SAMPLING_RATE_COMMAND){
				reply((byte) 0xff, (byte) 0x04, (byte) 0x80, (byte) 0x02);
			}
			else if(command==ShimmerObject.GET_SHIMMER_VERSION_COMMAND_NEW){
				reply((byte) 0xff, (byte) 0x25, (byte) 0x0A);
			}
			else if(command==ShimmerObject.GET_FW_VERSION_COMMAND){
				// LogAndStream (3) v1.0.52
				reply((byte) 0xff, (byte) 0x2f, (byte) 0x03, (byte) 0x00, (byte) 0x01, (byte) 0x00, (byte) 0x00, (byte) 52);
			}
			else if(command==ShimmerObject.GET_DAUGHTER_CARD_ID_COMMAND){
				reply((byte) 0xff, (byte) 0x65, (byte) 0x03, (byte) 0x30, (byte) 0x04, (byte) 0x02);
			}
			else if(command==ShimmerObject.SET_CRC_COMMAND){
				crcBytes = data[1];
				bareReply(ShimmerObject.ACK_COMMAND_PROCESSED);
			}
			else if(command==ShimmerObject.SET_FEATURE){
				// No event channel in this build; feature 4 as the test asks
				bareReply(data[1]==FEATURE_LOG_START_NACK ? logStartNackAnswer : ShimmerObject.NACK_COMMAND_PROCESSED);
			}
			// Nothing after the opt-in is answered: the test ends once the next command is out
		}

		@Override
		protected boolean bytesAvailableToBeRead() {
			return !rx.isEmpty();
		}

		@Override
		protected int availableBytes() {
			return rx.size();
		}

		@Override
		protected byte[] readBytes(int numberofBytes) {
			byte[] bytes = new byte[numberofBytes];
			for(int i=0;i<numberofBytes;i++){
				bytes[i] = readByte();
			}
			return bytes;
		}

		@Override
		protected byte readByte() {
			try {
				Byte b = rx.poll(2, TimeUnit.SECONDS);
				return b==null ? 0 : b;
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return 0;
			}
		}

		@Override
		protected void eventCommandRefused(byte command) {
			commandsRefused.add(command);
		}

		@Override
		protected void connectionLost() {
			connectionLost = true;
		}

		int indexOfOptIn() {
			synchronized(written){
				for(int i=0;i<written.size();i++){
					byte[] w = written.get(i);
					if(w[0]==ShimmerObject.SET_FEATURE && w.length>1 && w[1]==FEATURE_LOG_START_NACK){
						return i;
					}
				}
			}
			return -1;
		}
	}

	private LinkShimmer mDevice;

	@After
	public void tearDown() {
		if(mDevice!=null){
			mDevice.stopTimerCheckForAckOrResp();
			mDevice.stopTimerConnectingTimeout();
			if(mDevice.mIOThread!=null){
				mDevice.mIOThread.stop = true;
			}
		}
	}

	private void connectSequenceOptsIn(byte answer, Boolean expected) throws InterruptedException {
		mDevice = new LinkShimmer(answer);
		mDevice.startIoThread();
		mDevice.connectSequence();

		long deadline = System.currentTimeMillis() + 10000;
		int optIn = -1;
		while(System.currentTimeMillis()<deadline){
			optIn = mDevice.indexOfOptIn();
			if(optIn>=0 && mDevice.written.size()>optIn+1){
				break;
			}
			Thread.sleep(10);
		}

		assertTrue("the connect sequence sent the opt-in through Shimmer.writeBytes()", optIn>=0);
		assertArrayEquals(new byte[] {ShimmerObject.SET_FEATURE, FEATURE_LOG_START_NACK, 1}, mDevice.written.get(optIn));
		assertTrue("the connect sequence went on after its answer", mDevice.written.size()>optIn+1);
		assertEquals(expected, mDevice.isLogStartNackEnabled());
		assertTrue("the app is not told of either NACK", mDevice.commandsRefused.isEmpty());
		assertFalse(mDevice.connectionLost);
	}

	@Test
	public void theConnectSequenceOptsIn() throws InterruptedException {
		connectSequenceOptsIn(ShimmerObject.ACK_COMMAND_PROCESSED, Boolean.TRUE);
	}

	@Test
	public void theConnectSequenceCarriesOnWhenTheFeatureIsNacked() throws InterruptedException {
		connectSequenceOptsIn(ShimmerObject.NACK_COMMAND_PROCESSED, Boolean.FALSE);
	}
}
