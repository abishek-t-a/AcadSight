package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateSchoolRequest;
import com.acadsight.backend.dto.SchoolResponse;
import com.acadsight.backend.dto.UpdateSchoolRequest;
import com.acadsight.backend.service.SchoolService;
import jakarta.validation.Valid;
import org.apache.coyote.Response;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools")
public class SchoolController {

    private final SchoolService schoolService;

    public SchoolController(SchoolService schoolService) {
        this.schoolService = schoolService;
    }

    @PostMapping
    public ResponseEntity<SchoolResponse> createSchool(@Valid @RequestBody CreateSchoolRequest request) {
        SchoolResponse response = schoolService.createSchool(request);

        URI location = URI.create("/api/schools/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public ResponseEntity<List<SchoolResponse>> getAllSchools() {
        List<SchoolResponse> schools = schoolService.getAllSchools();

        return ResponseEntity.ok(schools);
    }

    @GetMapping("/{id}")
    public ResponseEntity<SchoolResponse> getSchoolById(@PathVariable Long id) {
        SchoolResponse response = schoolService.getSchoolById(id);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<SchoolResponse> updateSchool(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSchoolRequest request) {

        SchoolResponse response = schoolService.updateSchool(id, request);

        return ResponseEntity.ok(response);
    }
}
