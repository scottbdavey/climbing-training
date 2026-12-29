package com.climbtraining.actual;

import com.climbtraining.climbing.ClimbDiscipline;
import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/** The climbing part of an actual session: one row per attempt, in order (SPEC §4.6). */
@Entity
@Table(name = "climbing_session")
public class ClimbingSession extends BaseEntity {

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "actual_session_id", nullable = false, updatable = false)
	private ActualSession actualSession;

	@Enumerated(EnumType.STRING)
	@Column(name = "discipline_focus", length = 16)
	private ClimbDiscipline disciplineFocus;

	@Column(length = 4000)
	private String notes;

	@OneToMany(mappedBy = "climbingSession", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("attemptNumber")
	private List<ClimbingAttempt> attempts = new ArrayList<>();

	protected ClimbingSession() {
	}

	ClimbingSession(ActualSession actualSession) {
		this.actualSession = actualSession;
	}

	ClimbingAttempt addAttempt(ClimbingAttempt attempt) {
		attempts.add(attempt);
		return attempt;
	}

	void removeAttempt(ClimbingAttempt attempt) {
		attempts.remove(attempt);
		int number = 1;
		for (ClimbingAttempt remaining : attempts) {
			remaining.setAttemptNumber(number++);
		}
	}

	int nextAttemptNumber() {
		return attempts.size() + 1;
	}

	public ActualSession getActualSession() {
		return actualSession;
	}

	public ClimbDiscipline getDisciplineFocus() {
		return disciplineFocus;
	}

	void setDisciplineFocus(ClimbDiscipline disciplineFocus) {
		this.disciplineFocus = disciplineFocus;
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

	public List<ClimbingAttempt> getAttempts() {
		return attempts;
	}

}
