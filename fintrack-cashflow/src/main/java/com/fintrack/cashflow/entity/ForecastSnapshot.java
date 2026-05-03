package com.fintrack.cashflow.entity;

import com.fintrack.common.audit.AuditEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "forecast_snapshots", schema = "cashflow")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ForecastSnapshot extends AuditEntity {
    
    @Id
    @Builder.Default
    private String id = UUID.randomUUID().toString();
    
    private String userId;
    private LocalDate forecastDate;
    private BigDecimal projectedInflow;
    private BigDecimal projectedOutflow;
    private BigDecimal netCashflow;
}
