
package com.dlight.atlasassist.paymentprovider;


import com.dlight.atlasassist.investigation.enums.PaymentOutcome;

public record PaymentProviderResult(
        PaymentOutcome outcome,
        String paymentToken
) {}
