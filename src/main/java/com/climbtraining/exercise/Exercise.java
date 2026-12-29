package com.climbtraining.exercise;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.reference.Equipment;
import com.climbtraining.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/**
 * An exercise in the global library or a coach's private library (SPEC §4.8). Exercises are soft-deleted
 * because history (prescriptions, actuals) keeps referring to them.
 */
@Entity
@Table(name = "exercise")
public class Exercise extends BaseEntity {

	@Column(nullable = false, length = 120, updatable = false)
	private String slug;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(length = 4000)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private ExerciseCategory category;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16, updatable = false)
	private ExerciseVisibility visibility;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "owner_user_id")
	private User owner;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	@ElementCollection
	@CollectionTable(name = "exercise_metric", joinColumns = @JoinColumn(name = "exercise_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "metric", nullable = false, length = 16)
	@BatchSize(size = 50)
	private Set<ExerciseMetric> metrics = new HashSet<>();

	@ElementCollection
	@CollectionTable(name = "exercise_adaptation", joinColumns = @JoinColumn(name = "exercise_id"))
	@BatchSize(size = 50)
	private List<ExerciseAdaptation> adaptations = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "exercise_equipment_requirement", joinColumns = @JoinColumn(name = "exercise_id"))
	@BatchSize(size = 50)
	private List<EquipmentRequirement> equipment = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "exercise_variation", joinColumns = @JoinColumn(name = "exercise_id"))
	@BatchSize(size = 50)
	private List<ExerciseVariation> variations = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "exercise_instruction", joinColumns = @JoinColumn(name = "exercise_id"))
	@OrderBy("stepNumber")
	@BatchSize(size = 50)
	private List<ExerciseInstruction> instructions = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "exercise_body_area", joinColumns = @JoinColumn(name = "exercise_id"))
	@BatchSize(size = 50)
	private List<ExerciseBodyArea> bodyAreas = new ArrayList<>();

	@OneToMany(mappedBy = "exercise", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<ExerciseVideo> videos = new ArrayList<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected Exercise() {
	}

	private Exercise(String slug, String name, ExerciseCategory category, ExerciseVisibility visibility, User owner) {
		this.slug = slug;
		this.name = name;
		this.category = category;
		this.visibility = visibility;
		this.owner = owner;
	}

	public static Exercise global(String slug, String name, ExerciseCategory category) {
		return new Exercise(slug, name, category, ExerciseVisibility.GLOBAL, null);
	}

	public static Exercise privateTo(User owner, String slug, String name, ExerciseCategory category) {
		return new Exercise(slug, name, category, ExerciseVisibility.PRIVATE, owner);
	}

	public boolean isGlobal() {
		return visibility == ExerciseVisibility.GLOBAL;
	}

	public boolean isOwnedBy(User user) {
		return owner != null && Objects.equals(owner.getId(), user.getId());
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public void softDelete(Instant now) {
		if (deletedAt == null) {
			deletedAt = now;
		}
	}

	public void replaceMetrics(Collection<ExerciseMetric> metrics) {
		this.metrics.clear();
		this.metrics.addAll(metrics.isEmpty() ? Set.of() : EnumSet.copyOf(metrics));
	}

	public void replaceAdaptations(Collection<ExerciseAdaptation> adaptations) {
		this.adaptations.clear();
		this.adaptations.addAll(adaptations);
	}

	public void replaceEquipment(Collection<EquipmentRequirement> equipment) {
		this.equipment.clear();
		this.equipment.addAll(equipment);
	}

	public void replaceVariations(Collection<ExerciseVariation> variations) {
		this.variations.clear();
		this.variations.addAll(variations);
	}

	public void replaceInstructions(Collection<ExerciseInstruction> instructions) {
		this.instructions.clear();
		this.instructions.addAll(instructions);
	}

	public void replaceBodyAreas(Collection<ExerciseBodyArea> bodyAreas) {
		this.bodyAreas.clear();
		this.bodyAreas.addAll(bodyAreas);
	}

	public ExerciseVideo addVideo(String url, VideoProvider provider, String title, Integer startSeconds,
			Integer endSeconds, User addedBy) {
		ExerciseVideo video = new ExerciseVideo(this, url, provider, title, startSeconds, endSeconds, addedBy);
		videos.add(video);
		return video;
	}

	public boolean removeVideo(Long videoId) {
		return videos.removeIf(video -> Objects.equals(video.getId(), videoId));
	}

	public String getSlug() {
		return slug;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public ExerciseCategory getCategory() {
		return category;
	}

	public void setCategory(ExerciseCategory category) {
		this.category = category;
	}

	public ExerciseVisibility getVisibility() {
		return visibility;
	}

	public User getOwner() {
		return owner;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public Set<ExerciseMetric> getMetrics() {
		return metrics;
	}

	public List<ExerciseAdaptation> getAdaptations() {
		return adaptations;
	}

	public List<EquipmentRequirement> getEquipment() {
		return equipment;
	}

	/** Equipment with this code from any requirement group: the implements this exercise can be done with. */
	public Optional<Equipment> findEquipment(String code) {
		return equipment.stream()
			.map(EquipmentRequirement::getEquipment)
			.filter(candidate -> candidate.getCode().equals(code))
			.findFirst();
	}

	public List<ExerciseVariation> getVariations() {
		return variations;
	}

	public List<ExerciseInstruction> getInstructions() {
		return instructions;
	}

	public List<ExerciseBodyArea> getBodyAreas() {
		return bodyAreas;
	}

	public List<ExerciseVideo> getVideos() {
		return videos;
	}

}
