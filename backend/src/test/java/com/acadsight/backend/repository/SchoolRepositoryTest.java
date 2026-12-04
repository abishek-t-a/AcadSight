package com.acadsight.backend.repository;

import com.acadsight.backend.entity.School;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class SchoolRepositoryTest {

    @Autowired
    private SchoolRepository schoolRepository;

    @Test
    void shouldSaveAndRetrieveSchool() {

        School school = new School();
        school.setName("ABC Matriculation School");
        school.setAddress("Madurai, Tamil Nadu");

        School savedSchool = schoolRepository.save(school);

        assertThat(savedSchool.getId()).isNotNull();

        School retrievedSchool = schoolRepository
                .findById(savedSchool.getId())
                .orElseThrow();

        assertThat(retrievedSchool.getName())
                .isEqualTo("ABC Matriculation School");
    }
}
