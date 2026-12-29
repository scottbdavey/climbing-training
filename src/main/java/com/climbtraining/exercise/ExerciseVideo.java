package com.climbtraining.exercise;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A link to an externally hosted video; nothing is embedded or hosted (SPEC §4.8). */
@Entity
@Table(name = "exercise_video")
public class ExerciseVideo extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "exercise_id", nullable = false, updatable = false)
	private Exercise exercise;

	@Column(nullable = false, length = 2000)
	private String url;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private VideoProvider provider;

	@Column(length = 200)
	private String title;

	@Column(name = "start_s")
	private Integer startSeconds;

	@Column(name = "end_s")
	private Integer endSeconds;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "added_by_user_id")
	private User addedBy;

	protected ExerciseVideo() {
	}

	ExerciseVideo(Exercise exercise, String url, VideoProvider provider, String title, Integer startSeconds,
			Integer endSeconds, User addedBy) {
		this.exercise = exercise;
		this.url = url;
		this.provider = provider;
		this.title = title;
		this.startSeconds = startSeconds;
		this.endSeconds = endSeconds;
		this.addedBy = addedBy;
	}

	public Exercise getExercise() {
		return exercise;
	}

	public String getUrl() {
		return url;
	}

	public VideoProvider getProvider() {
		return provider;
	}

	public String getTitle() {
		return title;
	}

	public Integer getStartSeconds() {
		return startSeconds;
	}

	public Integer getEndSeconds() {
		return endSeconds;
	}

}
