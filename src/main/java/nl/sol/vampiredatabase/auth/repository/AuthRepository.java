package nl.sol.vampiredatabase.auth.repository;

import static nl.sol.vampiredatabase.jooq.Tables.PERMISSIONS;
import static nl.sol.vampiredatabase.jooq.Tables.REFRESH_TOKENS;
import static nl.sol.vampiredatabase.jooq.Tables.ROLE_PERMISSIONS;
import static nl.sol.vampiredatabase.jooq.Tables.ROLES;
import static nl.sol.vampiredatabase.jooq.Tables.USERS;
import static nl.sol.vampiredatabase.jooq.Tables.USER_ROLES;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.model.RefreshTokenRecord;
import nl.sol.vampiredatabase.auth.model.UserAccount;
import org.jooq.DSLContext;
import org.jooq.Record;

@ApplicationScoped
public class AuthRepository {

    private final DSLContext dsl;

    public AuthRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    public Optional<UserAccount> findUserByUsername(String username) {
        Record record = dsl.select(
                USERS.ID,
                USERS.USERNAME,
                USERS.DISPLAY_NAME,
                USERS.PASSWORD_HASH,
                USERS.CLEARANCE_LEVEL,
                USERS.ACTIVE)
            .from(USERS)
            .where(USERS.USERNAME.eq(username))
            .fetchOne();

        return Optional.ofNullable(record).map(this::toUserAccount);
    }

    public Optional<AuthenticatedUser> findAuthenticatedUser(UUID userId) {
        Record record = dsl.select(
                USERS.ID,
                USERS.USERNAME,
                USERS.DISPLAY_NAME,
                USERS.CLEARANCE_LEVEL)
            .from(USERS)
            .where(USERS.ID.eq(userId))
            .and(USERS.ACTIVE.eq(true))
            .fetchOne();

        if (record == null) {
            return Optional.empty();
        }

        return Optional.of(new AuthenticatedUser(
            record.get(USERS.ID),
            record.get(USERS.USERNAME),
            record.get(USERS.DISPLAY_NAME),
            record.get(USERS.CLEARANCE_LEVEL),
            findRolesForUser(userId),
            findPermissionsForUser(userId)
        ));
    }

    public void storeRefreshToken(UUID tokenId, UUID userId, String tokenHash, OffsetDateTime expiresAt,
                                  String userAgent, String ipAddress) {
        dsl.insertInto(REFRESH_TOKENS)
            .columns(
                REFRESH_TOKENS.ID,
                REFRESH_TOKENS.USER_ID,
                REFRESH_TOKENS.TOKEN_HASH,
                REFRESH_TOKENS.EXPIRES_AT,
                REFRESH_TOKENS.USER_AGENT,
                REFRESH_TOKENS.IP_ADDRESS)
            .values(tokenId, userId, tokenHash, expiresAt, userAgent, ipAddress)
            .execute();
    }

    public Optional<RefreshTokenRecord> findRefreshToken(String tokenHash) {
        Record record = dsl.select(
                REFRESH_TOKENS.ID,
                REFRESH_TOKENS.USER_ID,
                REFRESH_TOKENS.TOKEN_HASH,
                REFRESH_TOKENS.EXPIRES_AT,
                REFRESH_TOKENS.REVOKED_AT)
            .from(REFRESH_TOKENS)
            .where(REFRESH_TOKENS.TOKEN_HASH.eq(tokenHash))
            .fetchOne();

        return Optional.ofNullable(record).map(this::toRefreshTokenRecord);
    }

    public void revokeRefreshToken(UUID tokenId) {
        dsl.update(REFRESH_TOKENS)
            .set(REFRESH_TOKENS.REVOKED_AT, OffsetDateTime.now())
            .set(REFRESH_TOKENS.LAST_USED_AT, OffsetDateTime.now())
            .where(REFRESH_TOKENS.ID.eq(tokenId))
            .execute();
    }

    public void rotateRefreshToken(UUID previousTokenId, UUID nextTokenId) {
        dsl.update(REFRESH_TOKENS)
            .set(REFRESH_TOKENS.REPLACED_BY_TOKEN_ID, nextTokenId)
            .set(REFRESH_TOKENS.LAST_USED_AT, OffsetDateTime.now())
            .where(REFRESH_TOKENS.ID.eq(previousTokenId))
            .execute();
    }

    public Set<String> findRolesForUser(UUID userId) {
        var ur = USER_ROLES.as("ur");
        var r = ROLES.as("r");

        return new LinkedHashSet<>(dsl.select(r.ROLE_NAME)
            .from(ur)
            .join(r)
            .on(ur.ROLE_ID.eq(r.ID))
            .where(ur.USER_ID.eq(userId))
            .fetch(r.ROLE_NAME));
    }

    public Set<String> findPermissionsForUser(UUID userId) {
        var ur = USER_ROLES.as("ur");
        var rp = ROLE_PERMISSIONS.as("rp");
        var p = PERMISSIONS.as("p");

        return new LinkedHashSet<>(dsl.selectDistinct(p.PERMISSION_NAME)
            .from(ur)
            .join(rp)
            .on(ur.ROLE_ID.eq(rp.ROLE_ID))
            .join(p)
            .on(rp.PERMISSION_ID.eq(p.ID))
            .where(ur.USER_ID.eq(userId))
            .fetch(p.PERMISSION_NAME));
    }

    private UserAccount toUserAccount(Record record) {
        return new UserAccount(
            record.get(USERS.ID),
            record.get(USERS.USERNAME),
            record.get(USERS.DISPLAY_NAME),
            record.get(USERS.PASSWORD_HASH),
            record.get(USERS.CLEARANCE_LEVEL),
            Boolean.TRUE.equals(record.get(USERS.ACTIVE))
        );
    }

    private RefreshTokenRecord toRefreshTokenRecord(Record record) {
        return new RefreshTokenRecord(
            record.get(REFRESH_TOKENS.ID),
            record.get(REFRESH_TOKENS.USER_ID),
            record.get(REFRESH_TOKENS.TOKEN_HASH),
            record.get(REFRESH_TOKENS.EXPIRES_AT),
            record.get(REFRESH_TOKENS.REVOKED_AT)
        );
    }
}
