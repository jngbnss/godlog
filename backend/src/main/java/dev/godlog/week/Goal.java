package dev.godlog.week;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
public class Goal {

	public enum Area { HEALTH, PORTFOLIO, ALGORITHM, CS, JOB, ENGLISH, ECONOMY, GROOMING, LIFE }

	public enum Tier { PRIMARY, RECOMMENDED }

	public enum MetricType { COUNT, MINUTES, DAYS }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@Enumerated(EnumType.STRING)
	Area area;

	@Enumerated(EnumType.STRING)
	Tier tier;

	String title;

	@Enumerated(EnumType.STRING)
	MetricType metricType;

	Integer weeklyTarget;

	boolean archived;

	int sortOrder;

	@Version
	long version;

	protected Goal() {
	}

	Goal(Area area, Tier tier, String title, MetricType metricType, Integer weeklyTarget) {
		this.area = area;
		this.tier = tier;
		this.title = title;
		this.metricType = metricType;
		this.weeklyTarget = weeklyTarget;
	}

	public Long getId() {
		return id;
	}

	public Area getArea() {
		return area;
	}

	public Tier getTier() {
		return tier;
	}

	public String getTitle() {
		return title;
	}

	public MetricType getMetricType() {
		return metricType;
	}

	public Integer getWeeklyTarget() {
		return weeklyTarget;
	}

	public boolean isArchived() {
		return archived;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public long getVersion() {
		return version;
	}
}
