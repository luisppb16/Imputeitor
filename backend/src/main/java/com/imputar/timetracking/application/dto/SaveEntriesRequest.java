package com.imputar.timetracking.application.dto;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import java.util.List;
@Data
public class SaveEntriesRequest {
    @NotEmpty private List<EntryLine> entries;
}
