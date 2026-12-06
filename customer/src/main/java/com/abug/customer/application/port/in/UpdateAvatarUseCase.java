package com.abug.customer.application.port.in;

import com.abug.customer.domain.Customer;
import org.springframework.web.multipart.MultipartFile;

public interface UpdateAvatarUseCase {
    Customer updateAvatar(MultipartFile file);
}
