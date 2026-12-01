package com.shimmerresearch.androidradiodriver;

import static org.junit.Assert.*;

import org.junit.After;
import org.junit.Test;

import com.clj.fastble.BleManager;

/**
 * DEV-1645: the IF820's module firmware v1.4.16.16, on every Shimmer3R shipped, never answers a
 * single BLE write of 64 bytes or more. A Shimmer3R's longer writes go in FastBle's split pieces,
 * of at most {@link Shimmer3BLEAndroid#SHIMMER3R_MAX_WRITE} bytes; a Shimmer3's go whole.
 */
public class AAPI_00010_Shimmer3RBleWritePiecesTest {

	private static final int SET_INFOMEM_LENGTH = 132;

	@After
	public void restoreFastBleDefault() {
		BleManager.getInstance().setSplitWriteNum(20);
	}

	@Test
	public void theShimmer3rLimitIsBelow64Bytes() {
		assertTrue(Shimmer3BLEAndroid.SHIMMER3R_MAX_WRITE < 64);
	}

	@Test
	public void aShimmer3rWriteLongerThanTheLimitIsSplitInto20BytePieces() {
		assertTrue(Shimmer3BLEAndroid.splitForShimmer3R(true, SET_INFOMEM_LENGTH));
		assertTrue(BleManager.getInstance().getSplitWriteNum() <= Shimmer3BLEAndroid.SHIMMER3R_MAX_WRITE);
	}

	@Test
	public void aShortShimmer3rWriteGoesWhole() {
		assertFalse(Shimmer3BLEAndroid.splitForShimmer3R(true, 1));
		assertFalse(Shimmer3BLEAndroid.splitForShimmer3R(true, Shimmer3BLEAndroid.SHIMMER3R_MAX_WRITE));
	}

	@Test
	public void aShimmer3WriteGoesWhole() {
		assertFalse(Shimmer3BLEAndroid.splitForShimmer3R(false, SET_INFOMEM_LENGTH));
	}

	@Test
	public void aSplitSizeAnAppRaisedIsBroughtBackForAShimmer3r() {
		BleManager.getInstance().setSplitWriteNum(200);
		assertTrue(Shimmer3BLEAndroid.splitForShimmer3R(true, SET_INFOMEM_LENGTH));
		assertEquals(Shimmer3BLEAndroid.SHIMMER3R_MAX_WRITE, BleManager.getInstance().getSplitWriteNum());
	}

	@Test
	public void aSmallerSplitSizeAnAppSetIsKept() {
		BleManager.getInstance().setSplitWriteNum(16);
		assertTrue(Shimmer3BLEAndroid.splitForShimmer3R(true, SET_INFOMEM_LENGTH));
		assertEquals(16, BleManager.getInstance().getSplitWriteNum());
	}
}
