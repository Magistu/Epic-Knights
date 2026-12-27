package com.magistuarmory.client.chain;

/** Geometry layouts supported by the held-item renderer. */
public enum FlailModelType {
    WOODEN_PENDULUM(0), SINGLE_CHAIN(1), TRIPLE_CHAIN(3);

    private final int chainCount;

    FlailModelType(int chainCount) {
        this.chainCount = chainCount;
    }

    int chainCount() {
        return chainCount;
    }
}
