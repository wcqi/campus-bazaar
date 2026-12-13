package com.campusbazaar.dao;

import com.campusbazaar.config.DatabaseConfig;
import com.campusbazaar.model.Category;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 商品分类数据访问对象，负责通过 JDBC 读写 categories 表。 */
public class CategoryDao {
    /** 查询全部分类，按 sort_order 升序、id 升序排列。 */
    public List<Category> findAll() throws SQLException {
        String sql = "SELECT id, name, sort_order, created_at FROM categories ORDER BY sort_order ASC, id ASC";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Category> categories = new ArrayList<>();
            while (rs.next()) {
                categories.add(map(rs));
            }
            return categories;
        }
    }

    /** 按主键查询分类。 */
    public Optional<Category> findById(long id) throws SQLException {
        String sql = "SELECT id, name, sort_order, created_at FROM categories WHERE id = ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /** 检查指定分类 ID 是否存在，用于在创建或修改商品时给出友好提示。 */
    public boolean existsById(long id) throws SQLException {
        String sql = "SELECT 1 FROM categories WHERE id = ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 检查分类名称是否已存在（排除指定 id，便于编辑时判重）。 */
    public boolean existsByName(String name, Long excludeId) throws SQLException {
        String sql = excludeId == null
                ? "SELECT 1 FROM categories WHERE name = ?"
                : "SELECT 1 FROM categories WHERE name = ? AND id <> ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            if (excludeId != null) {
                ps.setLong(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 新增商品分类并返回生成的主键 ID。 */
    public long create(Category category) throws SQLException {
        String sql = "INSERT INTO categories (name, sort_order) VALUES (?, ?)";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category.getName());
            ps.setInt(2, category.getSortOrder());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("新增分类成功但未能获取分类ID");
            }
        }
    }

    /** 修改分类名称与排序权重。 */
    public boolean update(Category category) throws SQLException {
        String sql = "UPDATE categories SET name = ?, sort_order = ? WHERE id = ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, category.getName());
            ps.setInt(2, category.getSortOrder());
            ps.setLong(3, category.getId());
            return ps.executeUpdate() == 1;
        }
    }

    /** 删除分类。 */
    public boolean deleteById(long id) throws SQLException {
        String sql = "DELETE FROM categories WHERE id = ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        }
    }

    private static Category map(ResultSet rs) throws SQLException {
        Category category = new Category();
        category.setId(rs.getLong("id"));
        category.setName(rs.getString("name"));
        category.setSortOrder(rs.getInt("sort_order"));
        if (rs.getTimestamp("created_at") != null) {
            category.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        }
        return category;
    }
}
