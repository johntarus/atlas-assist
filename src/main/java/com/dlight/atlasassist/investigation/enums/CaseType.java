package com.dlight.atlasassist.investigation.enums;

public enum CaseType {

    /** Applied payment without a token, or a reversed payment. */
    REVIEW,

    /** The provider has no record of the payment. */
    MISSING_PAYMENT;

    /**
     * The type of case an eligible investigation outcome leads to.
     *
     * @throws IllegalStateException for outcomes that never allow a case
     */
    public static CaseType forOutcome(PaymentOutcome outcome) {
        return switch (outcome) {
            case APPLIED, REVERSED -> REVIEW;
            case NOT_FOUND -> MISSING_PAYMENT;
            case PENDING, PROVIDER_UNAVAILABLE -> throw new IllegalStateException(
                    "No support case type for outcome " + outcome
            );
        };
    }
}
