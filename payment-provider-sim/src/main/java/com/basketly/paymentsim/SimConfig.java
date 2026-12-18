package com.basketly.paymentsim;

/**
 * Behaviour of the simulated provider.
 *
 * @param latencyMs   mean response time
 * @param jitterMs    uniform +/- jitter around the mean
 * @param declineRate share of charges declined by the issuer (HTTP 200, status DECLINED)
 * @param errorRate   share of charges failing with HTTP 503
 * @param stallRate   share of charges that hang for {@code stallMs} before answering
 * @param stallMs     how long a stalled charge hangs
 */
public record SimConfig(int latencyMs, int jitterMs, double declineRate, double errorRate, double stallRate,
                        int stallMs) {

    public static SimConfig calm() {
        return new SimConfig(120, 40, 0.04, 0.0005, 0.0, 20_000);
    }
}
