package com.climbtraining.gym;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A gym the user climbs at; at most one is primary (used for substitutions by default). */
@Entity
@Table(name = "user_gym")
public class UserGym extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "gym_id", nullable = false)
	private Gym gym;

	@Column(name = "is_primary", nullable = false)
	private boolean primary;

	protected UserGym() {
	}

	UserGym(User user, Gym gym, boolean primary) {
		this.user = user;
		this.gym = gym;
		this.primary = primary;
	}

	public User getUser() {
		return user;
	}

	public Gym getGym() {
		return gym;
	}

	void setGym(Gym gym) {
		this.gym = gym;
	}

	public boolean isPrimary() {
		return primary;
	}

	void setPrimary(boolean primary) {
		this.primary = primary;
	}

}
