package com.imputar.identity.application.dto;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.UUID;
@Data
public class CreateHierarchyLinkRequest {
    @NotNull private UUID superiorId;
    @NotNull private UUID subordinateId;
}
