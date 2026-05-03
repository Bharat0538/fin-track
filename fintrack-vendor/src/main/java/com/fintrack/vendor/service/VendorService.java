package com.fintrack.vendor.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.vendor.dto.VendorRequest;
import com.fintrack.vendor.dto.VendorResponse;
import com.fintrack.vendor.entity.Vendor;
import com.fintrack.vendor.repository.VendorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class VendorService {

    private final VendorRepository vendorRepository;

    @Transactional
    public VendorResponse createVendor(String orgId, VendorRequest request) {
        Vendor vendor = Vendor.builder()
                .orgId(orgId)
                .name(request.getName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .address(request.getAddress())
                .taxId(request.getTaxId())
                .paymentTerms(request.getPaymentTerms() != null ? request.getPaymentTerms() : 30)
                .bankDetails(request.getBankDetails())
                .build();
        
        vendor = vendorRepository.save(vendor);
        log.info("Created vendor: {} for org: {}", vendor.getName(), orgId);
        return mapToResponse(vendor);
    }

    public Page<VendorResponse> getVendors(String orgId, Pageable pageable) {
        return vendorRepository.findByOrgId(orgId, pageable)
                .map(this::mapToResponse);
    }

    public VendorResponse getVendorById(String id, String orgId) {
        return vendorRepository.findByIdAndOrgId(id, orgId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new BusinessException("VENDOR_NOT_FOUND", "Vendor not found", HttpStatus.NOT_FOUND.value()));
    }

    @Transactional
    public VendorResponse updateVendor(String id, String orgId, VendorRequest request) {
        Vendor vendor = vendorRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("VENDOR_NOT_FOUND", "Vendor not found", HttpStatus.NOT_FOUND.value()));

        vendor.setName(request.getName());
        vendor.setEmail(request.getEmail());
        vendor.setPhone(request.getPhone());
        vendor.setAddress(request.getAddress());
        vendor.setTaxId(request.getTaxId());
        vendor.setPaymentTerms(request.getPaymentTerms());
        vendor.setBankDetails(request.getBankDetails());

        return mapToResponse(vendorRepository.save(vendor));
    }

    @Transactional
    public void deleteVendor(String id, String orgId) {
        Vendor vendor = vendorRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("VENDOR_NOT_FOUND", "Vendor not found", HttpStatus.NOT_FOUND.value()));
        vendor.setIsActive(false);
        vendorRepository.save(vendor);
    }

    private VendorResponse mapToResponse(Vendor vendor) {
        return VendorResponse.builder()
                .id(vendor.getId())
                .orgId(vendor.getOrgId())
                .name(vendor.getName())
                .email(vendor.getEmail())
                .phone(vendor.getPhone())
                .address(vendor.getAddress())
                .taxId(vendor.getTaxId())
                .paymentTerms(vendor.getPaymentTerms())
                .bankDetails(vendor.getBankDetails())
                .isActive(vendor.getIsActive())
                .createdAt(vendor.getCreatedAt())
                .build();
    }
}
