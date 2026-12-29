package com.climbtraining.climbing;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.gym.Gym;
import com.climbtraining.reference.Grade;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;

/**
 * A climb the user tries, reusable across sessions so projects can be tracked (SPEC §4.6). The grade is
 * kept as entered.
 */
@Entity
@Table(name = "climb")
public class Climb extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User owner;

	@Column(length = 200)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private ClimbDiscipline discipline;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "grade_id", nullable = false)
	private Grade grade;

	@Column(name = "crag_text", length = 200)
	private String cragText;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "gym_id")
	private Gym gym;

	@Enumerated(EnumType.STRING)
	@Column(name = "board_type", length = 16)
	private BoardType boardType;

	@Column(name = "board_angle_deg")
	private Short boardAngleDeg;

	@Column(name = "is_project", nullable = false)
	private boolean project;

	@Column(name = "sent_at")
	private Instant sentAt;

	@Version
	@Column(nullable = false)
	private int version;

	protected Climb() {
	}

	Climb(User owner, ClimbDiscipline discipline, Grade grade) {
		this.owner = owner;
		this.discipline = discipline;
		this.grade = grade;
	}

	public boolean isOwnedBy(User user) {
		return Objects.equals(owner.getId(), user.getId());
	}

	/** The first send counts; later sends don't move the date (SPEC §4.6). */
	public void recordSend(Instant at) {
		if (sentAt == null) {
			sentAt = at;
		}
	}

	public User getOwner() {
		return owner;
	}

	public String getName() {
		return name;
	}

	void setName(String name) {
		this.name = name;
	}

	public ClimbDiscipline getDiscipline() {
		return discipline;
	}

	void setDiscipline(ClimbDiscipline discipline) {
		this.discipline = discipline;
	}

	public Grade getGrade() {
		return grade;
	}

	void setGrade(Grade grade) {
		this.grade = grade;
	}

	public Gym getGym() {
		return gym;
	}

	void setGym(Gym gym) {
		this.gym = gym;
	}

	public String getCragText() {
		return cragText;
	}

	void setCragText(String cragText) {
		this.cragText = cragText;
	}

	public BoardType getBoardType() {
		return boardType;
	}

	void setBoardType(BoardType boardType) {
		this.boardType = boardType;
	}

	public Integer getBoardAngleDeg() {
		return boardAngleDeg == null ? null : boardAngleDeg.intValue();
	}

	void setBoardAngleDeg(Integer boardAngleDeg) {
		this.boardAngleDeg = boardAngleDeg == null ? null : boardAngleDeg.shortValue();
	}

	public boolean isProject() {
		return project;
	}

	void setProject(boolean project) {
		this.project = project;
	}

	public Instant getSentAt() {
		return sentAt;
	}

	void setSentAt(Instant sentAt) {
		this.sentAt = sentAt;
	}

}
