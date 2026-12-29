package com.climbtraining.reference;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.reference.ReferenceDataResponses.AdaptationResponse;
import com.climbtraining.reference.ReferenceDataResponses.EquipmentResponse;
import com.climbtraining.reference.ReferenceDataResponses.GradeResponse;
import com.climbtraining.reference.ReferenceDataResponses.GradeSystemResponse;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only lookup data. Admin editing of grade normalization comes with the admin endpoints. */
@Service
public class ReferenceDataService {

	private final AdaptationRepository adaptations;

	private final EquipmentRepository equipment;

	private final GradeSystemRepository gradeSystems;

	private final GradeRepository grades;

	public ReferenceDataService(AdaptationRepository adaptations, EquipmentRepository equipment,
			GradeSystemRepository gradeSystems, GradeRepository grades) {
		this.adaptations = adaptations;
		this.equipment = equipment;
		this.gradeSystems = gradeSystems;
		this.grades = grades;
	}

	@Transactional(readOnly = true)
	public List<AdaptationResponse> adaptations() {
		return adaptations.findAllByOrderByNameAsc().stream().map(AdaptationResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public List<EquipmentResponse> equipment() {
		return equipment.findAllByOrderByNameAsc().stream().map(EquipmentResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public List<GradeSystemResponse> gradeSystems() {
		return gradeSystems.findAllByOrderByIdAsc().stream().map(GradeSystemResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public List<GradeResponse> grades(Long systemId) {
		if (!gradeSystems.existsById(systemId)) {
			throw new ApiException(HttpStatus.NOT_FOUND, "grade-system-not-found", "Grade system not found.");
		}
		return grades.findBySystemIdOrderBySortOrderAsc(systemId).stream().map(GradeResponse::from).toList();
	}

	/** Validates a preferred display system: it must exist and belong to the expected scale. */
	@Transactional(readOnly = true)
	public String requireSystem(String code, GradeScale scale) {
		return gradeSystems.findByCode(code)
			.filter(system -> system.getScale() == scale)
			.map(GradeSystem::getCode)
			.orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-grade-system",
					"'" + code + "' is not a " + scale.name().toLowerCase(Locale.ROOT) + " grade system."));
	}

}
