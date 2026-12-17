package com.example.minifootballbookingsystem.common.time;

import java.io.Serializable;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;
import org.hibernate.type.SqlTypes;
import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.usertype.UserType;

/**
 * Hibernate {@link UserType} mapping {@link TimeOfDay} to PostgreSQL {@code TIME} columns
 * while preserving {@code 24:00:00} losslessly on both reads and writes.
 *
 * <p>Reads raw text via {@link ResultSet#getString(int)} (returning {@code "24:00:00"} directly
 * from PostgreSQL without {@link java.time.LocalTime} truncation) and binds parameters with
 * {@link Types#OTHER} so PostgreSQL parses {@code "24:00:00"} as {@code TIME}.
 */
public class TimeOfDayUserType implements UserType<TimeOfDay> {

    @Override
    public int getSqlType() {
        return SqlTypes.TIME;
    }

    @Override
    public Class<TimeOfDay> returnedClass() {
        return TimeOfDay.class;
    }

    @Override
    public boolean equals(TimeOfDay x, TimeOfDay y) {
        return Objects.equals(x, y);
    }

    @Override
    public int hashCode(TimeOfDay x) {
        return Objects.hashCode(x);
    }

    @Override
    public TimeOfDay nullSafeGet(ResultSet rs, int position, WrapperOptions options) throws SQLException {
        String raw = rs.getString(position);
        if (raw == null || rs.wasNull()) {
            return null;
        }
        return TimeOfDay.parseSql(raw);
    }

    @Override
    public void nullSafeSet(PreparedStatement st, TimeOfDay value, int index, WrapperOptions options)
        throws SQLException {
        if (value == null) {
            st.setNull(index, Types.TIME);
        } else {
            st.setObject(index, value.toSqlString(), Types.OTHER);
        }
    }

    @Override
    public TimeOfDay deepCopy(TimeOfDay value) {
        return value;
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public Serializable disassemble(TimeOfDay value) {
        return value;
    }

    @Override
    public TimeOfDay assemble(Serializable cached, Object owner) {
        return (TimeOfDay) cached;
    }

    @Override
    public Boolean isComparable() {
        return Boolean.TRUE;
    }
}
