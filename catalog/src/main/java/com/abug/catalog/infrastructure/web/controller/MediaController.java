package com.abug.catalog.infrastructure.web.controller;

import com.abug.catalog.application.command.MediaCommand;
import com.abug.catalog.application.port.in.ProductMediaUseCase;
import com.abug.catalog.common.response.ApiResponse;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.infrastructure.web.dto.MediaRequest;
import com.abug.catalog.infrastructure.web.dto.MediaResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class MediaController {
    private final ProductMediaUseCase media;

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{productId}/media")
    public ApiResponse<MediaResponse> add(@PathVariable UUID productId,
                                          @Valid @RequestBody MediaRequest request) {
        return ApiResponse.success(MediaResponse.from(media.add(ProductId.of(productId), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/media/{id}")
    public ApiResponse<Void> remove(@PathVariable UUID id) {
        media.remove(MediaId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/products/{productId}/media/reorder")
    public ApiResponse<Void> reorder(@PathVariable UUID productId, @RequestBody List<UUID> mediaIds) {
        List<MediaId> ids = mediaIds == null ? List.of() : mediaIds.stream().map(MediaId::of).toList();
        media.reorder(ProductId.of(productId), ids);
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{productId}/media/{mediaId}/thumbnail")
    public ApiResponse<Void> thumbnail(@PathVariable UUID productId, @PathVariable UUID mediaId) {
        media.setThumbnail(ProductId.of(productId), MediaId.of(mediaId));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/products/{productId}/media")
    public ApiResponse<List<MediaResponse>> list(@PathVariable UUID productId) {
        return ApiResponse.success(media.list(ProductId.of(productId)).stream().map(MediaResponse::from).toList());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/variants/{variantId}/media")
    public ApiResponse<MediaResponse> assignVariant(@PathVariable UUID variantId,
                                                    @Valid @RequestBody MediaRequest request) {
        return ApiResponse.success(
                MediaResponse.from(media.assignVariant(VariantId.of(variantId), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/variants/{variantId}/media/{mediaId}")
    public ApiResponse<Void> removeVariant(@PathVariable UUID variantId, @PathVariable UUID mediaId) {
        media.removeVariant(VariantId.of(variantId), MediaId.of(mediaId));
        return ApiResponse.success(null);
    }

    private static MediaCommand command(MediaRequest request) {
        return new MediaCommand(request.variantId(), request.resourceReference(), request.url(),
                request.mediaType(), request.position(), request.thumbnail());
    }
}
