package com.imputar.identity.application.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class BulkImportResult {
    private int created;
    private int updated;
    private int failed;
    private List<String> errors;
}
