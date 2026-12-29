package com.climbtraining.reference;

import com.climbtraining.reference.ReferenceDataResponses.AdaptationResponse;
import com.climbtraining.reference.ReferenceDataResponses.EquipmentResponse;
import com.climbtraining.reference.ReferenceDataResponses.GradeResponse;
import com.climbtraining.reference.ReferenceDataResponses.GradeSystemResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class ReferenceDataController {

	private final ReferenceDataService referenceData;

	ReferenceDataController(ReferenceDataService referenceData) {
		this.referenceData = referenceData;
	}

	@GetMapping("/adaptations")
	List<AdaptationResponse> adaptations() {
		return referenceData.adaptations();
	}

	@GetMapping("/equipment")
	List<EquipmentResponse> equipment() {
		return referenceData.equipment();
	}

	@GetMapping("/grade-systems")
	List<GradeSystemResponse> gradeSystems() {
		return referenceData.gradeSystems();
	}

	@GetMapping("/grade-systems/{id}/grades")
	List<GradeResponse> grades(@PathVariable Long id) {
		return referenceData.grades(id);
	}

}
