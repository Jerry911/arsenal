package com.pleysje.repo;

import com.pleysje.domain.Enums.FormType;
import com.pleysje.domain.Province;
import com.pleysje.domain.ProvinceTemplate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProvinceTemplateRepository extends JpaRepository<ProvinceTemplate, Long> {

    Optional<ProvinceTemplate> findByProvinceAndFormType(Province province, FormType formType);

    default Optional<ProvinceTemplate> findByProvince(Province province) {
        return findByProvinceAndFormType(province, FormType.MODEL4);
    }
}
