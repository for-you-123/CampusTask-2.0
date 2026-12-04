package com.an.campustaskapi.market;

/** 每个领取者的独立进度，与任务的开放状态无关。 */
public enum ClaimStatus {
    CLAIMED, CANCELLED, SUBMITTED, APPROVED, REJECTED
}
