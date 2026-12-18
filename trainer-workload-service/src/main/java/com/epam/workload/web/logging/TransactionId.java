package com.epam.workload.web.logging;

import org.slf4j.MDC;

public final class TransactionId {

    public static final String HEADER = "X-Transaction-Id";
    public static final String MDC_KEY = "transactionId";

    private TransactionId() {
    }

    public static String current() {
        return MDC.get(MDC_KEY);
    }
}
