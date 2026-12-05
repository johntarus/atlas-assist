
package com.dlight.atlasassist.account.dto;

import com.dlight.atlasassist.account.entity.Account;

import java.util.UUID;

public record AccountResponse(
        UUID id,
        String accountNumber,
        String customerName,
        String currency
) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getCustomerName(),
                account.getCurrency()
        );
    }
}
