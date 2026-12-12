package com.campusbazaar.dao;

import com.campusbazaar.config.DatabaseConfig;
import com.campusbazaar.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JDBC data access for products. All user values are bound parameters. */
public class ProductDao {
    private static final String COLUMNS = "id, seller_id, category_id, title, description, price, "
            + "campus_location, image_url, status, off_shelf_reason, created_at, updated_at";

    public long create(Product product) throws SQLException {
        String sql = "INSERT INTO products (seller_id, category_id, title, description, price, campus_location, image_url, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, product);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
                throw new SQLException("创建商品成功但未能获取商品ID");
            }
        }
    }

    public Optional<Product> findById(long id) throws SQLException {
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    public List<Product> findAll() throws SQLException { return search(null, null); }

    /** Searches title substring and/or category; null filters are ignored. */
    public List<Product> search(String title, Long categoryId) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT ").append(COLUMNS).append(" FROM products WHERE 1=1");
        if (title != null && !title.isBlank()) sql.append(" AND title LIKE ?");
        if (categoryId != null) sql.append(" AND category_id = ?");
        sql.append(" ORDER BY created_at DESC, id DESC");
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (title != null && !title.isBlank()) ps.setString(i++, "%" + title.trim() + "%");
            if (categoryId != null) ps.setLong(i, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Product> products = new ArrayList<>();
                while (rs.next()) products.add(map(rs));
                return products;
            }
        }
    }

    public boolean update(Product product) throws SQLException {
        String sql = "UPDATE products SET seller_id=?, category_id=?, title=?, description=?, price=?, campus_location=?, image_url=?, status=? WHERE id=?";
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, product);
            ps.setLong(9, product.getId());
            return ps.executeUpdate() == 1;
        }
    }

    public boolean deleteById(long id) throws SQLException {
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id=?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        }
    }

    private static void bind(PreparedStatement ps, Product p) throws SQLException {
        ps.setLong(1, p.getSellerId()); ps.setLong(2, p.getCategoryId()); ps.setString(3, p.getTitle());
        ps.setString(4, p.getDescription()); ps.setBigDecimal(5, p.getPrice()); ps.setString(6, p.getCampusLocation());
        ps.setString(7, p.getImageUrl()); ps.setString(8, p.getStatus() == null ? "ON_SALE" : p.getStatus());
    }

    private static Product map(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.setId(rs.getLong("id")); p.setSellerId(rs.getLong("seller_id")); p.setCategoryId(rs.getLong("category_id"));
        p.setTitle(rs.getString("title")); p.setDescription(rs.getString("description")); p.setPrice(rs.getBigDecimal("price"));
        p.setCampusLocation(rs.getString("campus_location")); p.setImageUrl(rs.getString("image_url"));
        p.setStatus(rs.getString("status")); p.setOffShelfReason(rs.getString("off_shelf_reason"));
        if (rs.getTimestamp("created_at") != null) p.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        if (rs.getTimestamp("updated_at") != null) p.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        return p;
    }
}
