package com.climbtraining.reference;

import java.math.BigDecimal;

public final class ReferenceDataResponses {

	private ReferenceDataResponses() {
	}

	public record AdaptationResponse(String code, String name) {

		public static AdaptationResponse from(Adaptation adaptation) {
			return new AdaptationResponse(adaptation.getCode(), adaptation.getName());
		}

	}

	public record EquipmentResponse(String code, String name) {

		public static EquipmentResponse from(Equipment equipment) {
			return new EquipmentResponse(equipment.getCode(), equipment.getName());
		}

	}

	public record GradeSystemResponse(Long id, String code, String name, GradeScale scale) {

		static GradeSystemResponse from(GradeSystem system) {
			return new GradeSystemResponse(system.getId(), system.getCode(), system.getName(), system.getScale());
		}

	}

	public record GradeResponse(Long id, String label, int sortOrder, BigDecimal normalizedDifficulty) {

		static GradeResponse from(Grade grade) {
			return new GradeResponse(grade.getId(), grade.getLabel(), grade.getSortOrder(),
					grade.getNormalizedDifficulty());
		}

	}

	/** A grade embedded in another resource (e.g. a goal's target), labelled with its system. */
	public record GradeRef(Long id, String system, String label, BigDecimal normalizedDifficulty) {

		public static GradeRef from(Grade grade) {
			return grade == null ? null : new GradeRef(grade.getId(), grade.getSystem().getCode(), grade.getLabel(),
					grade.getNormalizedDifficulty());
		}

	}

}
