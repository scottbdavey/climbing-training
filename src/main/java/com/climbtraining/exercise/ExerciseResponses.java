package com.climbtraining.exercise;

import com.climbtraining.reference.BodyArea;
import com.climbtraining.reference.Equipment;
import com.climbtraining.user.User;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class ExerciseResponses {

	private ExerciseResponses() {
	}

	public record Owner(Long id, String displayName) {

		static Owner from(User user) {
			return user == null ? null : new Owner(user.getId(), user.getDisplayName());
		}

	}

	public record AdaptationRef(String code, String name, AdaptationEmphasis emphasis) {

	}

	public record EquipmentRef(String code, String name) {

		static EquipmentRef from(Equipment equipment) {
			return new EquipmentRef(equipment.getCode(), equipment.getName());
		}

	}

	public record VariationRef(Long id, String slug, String name, VariationRelation relation) {

	}

	public record InstructionResponse(int step, String text, String cue, String safetyNote) {

	}

	public record BodyAreaLoad(BodyArea bodyArea, LoadLevel loadLevel) {

	}

	public record VideoResponse(Long id, String url, VideoProvider provider, String title, Integer startSeconds,
			Integer endSeconds) {

		static VideoResponse from(ExerciseVideo video) {
			return new VideoResponse(video.getId(), video.getUrl(), video.getProvider(), video.getTitle(),
					video.getStartSeconds(), video.getEndSeconds());
		}

	}

	public record ExerciseSummary(Long id, String slug, String name, ExerciseCategory category,
			ExerciseVisibility visibility, List<AdaptationRef> adaptations, List<List<EquipmentRef>> equipment) {

		static ExerciseSummary from(Exercise exercise) {
			return new ExerciseSummary(exercise.getId(), exercise.getSlug(), exercise.getName(),
					exercise.getCategory(), exercise.getVisibility(), adaptationRefs(exercise), equipmentGroups(exercise));
		}

	}

	public record ExerciseDetail(Long id, String slug, String name, String description, ExerciseCategory category,
			ExerciseVisibility visibility, Owner owner, List<ExerciseMetric> defaultMetrics,
			List<AdaptationRef> adaptations, List<List<EquipmentRef>> equipment, List<VariationRef> variations,
			List<InstructionResponse> instructions, List<BodyAreaLoad> bodyAreas, List<VideoResponse> videos,
			Instant deletedAt, Instant createdAt, Instant updatedAt) {

		static ExerciseDetail from(Exercise exercise) {
			return new ExerciseDetail(exercise.getId(), exercise.getSlug(), exercise.getName(),
					exercise.getDescription(), exercise.getCategory(), exercise.getVisibility(),
					Owner.from(exercise.getOwner()), exercise.getMetrics().stream().sorted().toList(),
					adaptationRefs(exercise), equipmentGroups(exercise), variationRefs(exercise), instructionSteps(exercise),
					exercise.getBodyAreas()
						.stream()
						.map(area -> new BodyAreaLoad(area.getBodyArea(), area.getLoadLevel()))
						.sorted(Comparator.comparing(BodyAreaLoad::bodyArea))
						.toList(),
					exercise.getVideos().stream().map(VideoResponse::from).toList(), exercise.getDeletedAt(),
					exercise.getCreatedAt(), exercise.getUpdatedAt());
		}

	}

	/** PRIMARY before SECONDARY, then by code, so output is stable regardless of storage order. */
	private static List<AdaptationRef> adaptationRefs(Exercise exercise) {
		return exercise.getAdaptations()
			.stream()
			.map(a -> new AdaptationRef(a.getAdaptation().getCode(), a.getAdaptation().getName(), a.getEmphasis()))
			.sorted(Comparator.comparing(AdaptationRef::emphasis).thenComparing(AdaptationRef::code))
			.toList();
	}

	private static List<List<EquipmentRef>> equipmentGroups(Exercise exercise) {
		Map<Integer, List<EquipmentRef>> groups = exercise.getEquipment()
			.stream()
			.collect(Collectors.groupingBy(EquipmentRequirement::getGroup, TreeMap::new,
					Collectors.mapping(r -> EquipmentRef.from(r.getEquipment()), Collectors.toList())));
		return groups.values()
			.stream()
			.map(group -> group.stream().sorted(Comparator.comparing(EquipmentRef::code)).toList())
			.toList();
	}

	/** Deleted variations are hidden; history keeps the exercise itself, not its variation list. */
	private static List<VariationRef> variationRefs(Exercise exercise) {
		return exercise.getVariations()
			.stream()
			.filter(v -> !v.getVariation().isDeleted())
			.map(v -> new VariationRef(v.getVariation().getId(), v.getVariation().getSlug(),
					v.getVariation().getName(), v.getRelation()))
			.sorted(Comparator.comparing(VariationRef::relation).thenComparing(VariationRef::name))
			.toList();
	}

	private static List<InstructionResponse> instructionSteps(Exercise exercise) {
		return exercise.getInstructions()
			.stream()
			.sorted(Comparator.comparingInt(ExerciseInstruction::getStepNumber))
			.map(i -> new InstructionResponse(i.getStepNumber(), i.getText(), i.getCue(), i.getSafetyNote()))
			.toList();
	}

}
