
package com.dlight.atlasassist.account.service;

import com.dlight.atlasassist.account.dto.AccountResponse;
import com.dlight.atlasassist.common.Tenant;

public interface AccountService {

    AccountResponse getAccountByAccountNumber(
            String accountNumber,
            Tenant tenant
    );
}
