package com.rupeek.hotelbooking.property;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PropertyRepository extends JpaRepository<Property, UUID> {

	/**
	 * Active properties that have at least one active room type, with an optional
	 * case-insensitive city filter. An EXISTS subquery keeps pagination correct — a
	 * collection join would duplicate rows and inflate the page.
	 *
	 * <p>The explicit count query applies the same filters, so the reported total
	 * is the number of eligible properties rather than the page size.
	 */
	@Query(value = """
			select p from Property p
			where p.status = com.rupeek.hotelbooking.property.PropertyStatus.ACTIVE
			  and exists (
			      select rt.id from RoomType rt
			      where rt.propertyId = p.id
			        and rt.status = com.rupeek.hotelbooking.roomtype.RoomTypeStatus.ACTIVE
			  )
			  and (:city is null or lower(p.location.city) = lower(:city))
			""",
			countQuery = """
			select count(p) from Property p
			where p.status = com.rupeek.hotelbooking.property.PropertyStatus.ACTIVE
			  and exists (
			      select rt.id from RoomType rt
			      where rt.propertyId = p.id
			        and rt.status = com.rupeek.hotelbooking.roomtype.RoomTypeStatus.ACTIVE
			  )
			  and (:city is null or lower(p.location.city) = lower(:city))
			""")
	Page<Property> findForDiscovery(@Param("city") String city, Pageable pageable);

	/**
	 * Eagerly initializes the lazy amenity collections of the given properties in a
	 * single query. The discovery query cannot fetch the collection itself — a join
	 * fetch on a paginated query would duplicate rows and corrupt the page — so this
	 * runs after paging, against the already-managed properties, which is why the
	 * returned list is not used.
	 */
	@EntityGraph(attributePaths = "amenities")
	List<Property> findByIdIn(Collection<UUID> ids);
}
