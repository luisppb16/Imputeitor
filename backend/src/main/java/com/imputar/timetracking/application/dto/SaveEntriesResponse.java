package com.imputar.timetracking.application.dto;
import lombok.*;
import java.util.List;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SaveEntriesResponse {
    private List<TimeEntryDto> saved;
    private List<ValidationWarning> warnings;
}
