package com.basketly.checkout.payment;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Records provider-side failures for the payments team's monthly acquirer review.
 * Written outside the checkout transaction so the record survives a rollback.
 */
@Component
public class ProviderIncidentLog {

    private static final Logger log = LoggerFactory.getLogger(ProviderIncidentLog.class);

    private static final String INSERT =
            "INSERT INTO provider_incidents (order_id, occurred_at, reason) VALUES (?, ?, ?)";

    private final DataSource dataSource;

    public ProviderIncidentLog(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void record(long orderId, String reason) {
        try (PreparedStatement ps = dataSource.getConnection().prepareStatement(INSERT)) {
            ps.setLong(1, orderId);
            ps.setTimestamp(2, Timestamp.from(Instant.now()));
            ps.setString(3, reason.length() > 500 ? reason.substring(0, 500) : reason);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.warn("Could not record provider incident for order {}", orderId, e);
        }
    }
}
