package com.abug.customer.application.usecase;

import com.abug.customer.application.port.in.UpdateAvatarUseCase;
import com.abug.customer.application.port.out.CurrentUserPort;
import com.abug.customer.application.port.out.MediaUploadPort;
import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.common.exception.AppException;
import com.abug.customer.common.exception.ErrorCode;
import com.abug.customer.domain.Customer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional
public class UpdateAvatarService implements UpdateAvatarUseCase {
    private final CustomerRepository customerRepository;
    private final CurrentUserPort currentUserPort;
    private final MediaUploadPort mediaUploadPort;

    @Override
    public Customer updateAvatar(MultipartFile file) {
        Customer customer = customerRepository.findByUserId(currentUserPort.currentUserId())
                .orElseThrow(() -> new AppException(ErrorCode.CUSTOMER_NOT_FOUND));
        MediaUploadPort.Snapshot uploadResult = mediaUploadPort.uploadMedia(file);
        customer.updateAvatar(uploadResult.url());
        return customerRepository.save(customer);
    }
}
