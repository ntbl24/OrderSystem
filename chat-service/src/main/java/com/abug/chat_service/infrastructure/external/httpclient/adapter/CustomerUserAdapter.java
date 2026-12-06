package com.abug.chat_service.infrastructure.external.httpclient.adapter;

import com.abug.chat_service.application.port.out.CustomerUserPort;
import com.abug.chat_service.common.exception.AppException;
import com.abug.chat_service.common.exception.ErrorCode;
import com.abug.chat_service.domain.valueobject.UserId;
import com.abug.chat_service.infrastructure.external.httpclient.CustomerClient;
import com.abug.chat_service.infrastructure.external.httpclient.dto.CustomerUserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class CustomerUserAdapter implements CustomerUserPort {
    private final CustomerClient customerClient;

    public Snapshot getCustomer(UserId userId){
        var userInfoResponse = customerClient.getCustomer(userId.toString());

        if(Objects.isNull(userInfoResponse)){
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }

        CustomerUserResponse userInfo = userInfoResponse.getData();

        return new Snapshot(userInfo.userId(), userInfo.username(), userInfo.firstName(), userInfo.lastName(), userInfo.avatar());
    }
}
