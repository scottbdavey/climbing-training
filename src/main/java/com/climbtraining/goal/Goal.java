package com.climbtraining.goal;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.reference.Grade;
import com.climbtraining.user.User;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Entity
@Table(name = "goal")
public class Goal extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(length = 4000)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(length = 16)
	private ClimbingDiscipline discipline;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "target_grade_id")
	private Grade targetGrade;

	@Column(name = "target_date")
	private LocalDate targetDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private GoalStatus status = GoalStatus.ACTIVE;

	@ElementCollection
	@CollectionTable(name = "goal_adaptation", joinColumns = @JoinColumn(name = "goal_id"))
	private List<GoalAdaptation> adaptations = new ArrayList<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected Goal() {
	}

	public Goal(User user, String title) {
		this.user = user;
		this.title = title;
	}

	public void replaceAdaptations(Collection<GoalAdaptation> adaptations) {
		this.adaptations.clear();
		this.adaptations.addAll(adaptations);
	}

	public User getUser() {
		return user;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public ClimbingDiscipline getDiscipline() {
		return discipline;
	}

	public void setDiscipline(ClimbingDiscipline discipline) {
		this.discipline = discipline;
	}

	public Grade getTargetGrade() {
		return targetGrade;
	}

	public void setTargetGrade(Grade targetGrade) {
		this.targetGrade = targetGrade;
	}

	public LocalDate getTargetDate() {
		return targetDate;
	}

	public void setTargetDate(LocalDate targetDate) {
		this.targetDate = targetDate;
	}

	public GoalStatus getStatus() {
		return status;
	}

	public void setStatus(GoalStatus status) {
		this.status = status;
	}

	public List<GoalAdaptation> getAdaptations() {
		return adaptations;
	}

	public int getVersion() {
		return version;
	}

}
