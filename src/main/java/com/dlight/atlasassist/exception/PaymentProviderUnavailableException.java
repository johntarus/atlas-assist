
package com.dlight.atlasassist.exception;

public class PaymentProviderUnavailableException extends RuntimeException {

    public PaymentProviderUnavailableException(String message) {
        super(message);
    }

    public PaymentProviderUnavailableException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }
}
