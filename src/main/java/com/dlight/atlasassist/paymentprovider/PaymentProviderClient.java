
package com.dlight.atlasassist.paymentprovider;

public interface PaymentProviderClient {
    PaymentProviderResult investigate(String paymentReference);
}
