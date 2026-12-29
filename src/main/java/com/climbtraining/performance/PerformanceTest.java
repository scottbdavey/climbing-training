package com.climbtraining.performance;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.plan.GripType;
import com.climbtraining.plan.LoadType;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A recorded max under stated conditions (SPEC §4.12), e.g. a 10 s hang on 20 mm, half crimp, at +22 kg.
 * {@code actualSessionId} links it to a logged session without a hard dependency on that module.
 */
@Entity
@Table(name = "performance_test")
public class PerformanceTest extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "athlete_user_id", nullable = false, updatable = false)
	private User athlete;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "exercise_id", nullable = false)
	private Exercise exercise;

	@Column(name = "tested_on", nullable = false)
	private LocalDate testedOn;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "recorded_by_user_id", updatable = false)
	private User recordedBy;

	@Column(name = "edge_mm")
	private Integer edgeMm;

	@Enumerated(EnumType.STRING)
	@Column(name = "grip_type", length = 24)
	private GripType gripType;

	@Column(name = "duration_s")
	private Integer durationSeconds;

	@Column
	private Integer reps;

	@Enumerated(EnumType.STRING)
	@Column(name = "load_type", nullable = false, length = 24)
	private LoadType loadType;

	@Column(name = "load_value", precision = 6, scale = 2)
	private BigDecimal loadValue;

	@Column(name = "body_weight_kg_at_test", precision = 5, scale = 2)
	private BigDecimal bodyWeightKgAtTest;

	@Column(length = 2000)
	private String notes;

	@Column(name = "actual_session_id")
	private Long actualSessionId;

	protected PerformanceTest() {
	}

	PerformanceTest(User athlete, Exercise exercise, LocalDate testedOn, User recordedBy) {
		this.athlete = athlete;
		this.exercise = exercise;
		this.testedOn = testedOn;
		this.recordedBy = recordedBy;
	}

	public boolean isRecordedBy(User user) {
		return recordedBy != null && Objects.equals(recordedBy.getId(), user.getId());
	}

	public User getAthlete() {
		return athlete;
	}

	public Exercise getExercise() {
		return exercise;
	}

	public LocalDate getTestedOn() {
		return testedOn;
	}

	void setTestedOn(LocalDate testedOn) {
		this.testedOn = testedOn;
	}

	public User getRecordedBy() {
		return recordedBy;
	}

	public Integer getEdgeMm() {
		return edgeMm;
	}

	void setEdgeMm(Integer edgeMm) {
		this.edgeMm = edgeMm;
	}

	public GripType getGripType() {
		return gripType;
	}

	void setGripType(GripType gripType) {
		this.gripType = gripType;
	}

	public Integer getDurationSeconds() {
		return durationSeconds;
	}

	void setDurationSeconds(Integer durationSeconds) {
		this.durationSeconds = durationSeconds;
	}

	public Integer getReps() {
		return reps;
	}

	void setReps(Integer reps) {
		this.reps = reps;
	}

	public LoadType getLoadType() {
		return loadType;
	}

	public BigDecimal getLoadValue() {
		return loadValue;
	}

	void setLoad(LoadType loadType, BigDecimal loadValue) {
		this.loadType = loadType;
		this.loadValue = loadValue;
	}

	public BigDecimal getBodyWeightKgAtTest() {
		return bodyWeightKgAtTest;
	}

	void setBodyWeightKgAtTest(BigDecimal bodyWeightKgAtTest) {
		this.bodyWeightKgAtTest = bodyWeightKgAtTest;
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

	public Long getActualSessionId() {
		return actualSessionId;
	}

	void setActualSessionId(Long actualSessionId) {
		this.actualSessionId = actualSessionId;
	}

}
