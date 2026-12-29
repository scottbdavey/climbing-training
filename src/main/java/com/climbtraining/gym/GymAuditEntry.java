package com.climbtraining.gym;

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
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One change to a gym, with the state before and after, so it can be reviewed and reverted (SPEC §4.9). */
@Entity
@Table(name = "gym_audit_log")
public class GymAuditEntry extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "gym_id", nullable = false, updatable = false)
	private Gym gym;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "actor_user_id", updatable = false)
	private User actor;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24, updatable = false)
	private GymAuditAction action;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb", updatable = false)
	private Map<String, Object> before;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb", updatable = false)
	private Map<String, Object> after;

	protected GymAuditEntry() {
	}

	GymAuditEntry(Gym gym, User actor, GymAuditAction action, Map<String, Object> before,
			Map<String, Object> after) {
		this.gym = gym;
		this.actor = actor;
		this.action = action;
		this.before = before;
		this.after = after;
	}

	public Gym getGym() {
		return gym;
	}

	public User getActor() {
		return actor;
	}

	public GymAuditAction getAction() {
		return action;
	}

	public Map<String, Object> getBefore() {
		return before;
	}

	public Map<String, Object> getAfter() {
		return after;
	}

}
