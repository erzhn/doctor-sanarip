package com.telemedicine.system.dto;

import com.telemedicine.system.model.MedicalRecord;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MedicalRecordForm {

    @NotBlank(message = "Укажите диагноз")
    @Size(max = 1000, message = "Диагноз: не длиннее 1000 символов")
    private String diagnosis;

    @Size(max = 5000, message = "Заметки: не длиннее 5000 символов")
    private String notes;

    @Size(max = 5000, message = "Рекомендации: не длиннее 5000 символов")
    private String recommendations;

    public MedicalRecordForm(MedicalRecord record) {
        this.diagnosis = record.getDiagnosis();
        this.notes = record.getNotes();
        this.recommendations = record.getRecommendations();
    }
}
