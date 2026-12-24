package com.telemedicine.system.service;

import com.telemedicine.system.dto.MedicineForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Medicine;
import com.telemedicine.system.model.Specialty;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.MedicineRepository;
import com.telemedicine.system.repository.SpecialtyRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Справочники специальностей и лекарств. */
@Service
@RequiredArgsConstructor
public class DirectoryService {

    private final SpecialtyRepository specialtyRepository;
    private final DoctorRepository doctorRepository;
    private final MedicineRepository medicineRepository;

    @Transactional(readOnly = true)
    public List<Specialty> findSpecialties() {
        return specialtyRepository.findAllByOrderByName();
    }

    @Transactional
    public void addSpecialty(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty() || value.length() > 100) {
            throw new BusinessException("Название специальности: от 1 до 100 символов");
        }
        if (specialtyRepository.existsByNameIgnoreCase(value)) {
            throw new BusinessException("Такая специальность уже есть");
        }
        specialtyRepository.save(new Specialty(value));
    }

    @Transactional
    public void deleteSpecialty(Long id) {
        if (doctorRepository.existsBySpecialtyId(id)) {
            throw new BusinessException("Специальность указана у врачей, удалить её нельзя");
        }
        specialtyRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<Medicine> findMedicines() {
        return medicineRepository.findAllByOrderByName();
    }

    @Transactional
    public void addMedicine(MedicineForm form) {
        String name = form.getName().trim();
        if (medicineRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessException("Такое лекарство уже есть");
        }
        Medicine medicine = new Medicine();
        medicine.setName(name);
        medicine.setDescription(form.getDescription());
        medicine.setPrice(form.getPrice());
        medicine.setPrescriptionRequired(form.isPrescriptionRequired());
        medicineRepository.save(medicine);
    }

    @Transactional
    public void updatePrice(Long id, BigDecimal price) {
        if (price == null || price.signum() < 0 || price.compareTo(new BigDecimal("99999999")) > 0) {
            throw new BusinessException("Проверьте цену");
        }
        getMedicine(id).setPrice(price.setScale(2, RoundingMode.HALF_UP));
    }

    @Transactional
    public void setMedicineActive(Long id, boolean active) {
        getMedicine(id).setActive(active);
    }

    private Medicine getMedicine(Long id) {
        return medicineRepository.findById(id).orElseThrow(() -> new NotFoundException("Лекарство не найдено"));
    }
}
