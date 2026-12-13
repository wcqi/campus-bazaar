package com.campusbazaar.dao;

import com.campusbazaar.config.DatabaseConfig;
import com.campusbazaar.model.Category;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 商品分类数据访问对象，负责通过 JDBC 查询 categories 表。 */
public class CategoryDao {
    /** 查询全部分类，按 sort_order 升序、id 升序排列。 */
    public List<Category> findAll() throws SQLException {
        String sql = "SELECT id, name, sort_order, created_at FROM categories ORDER BY sort_order ASC, id ASC";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Category> categories = new ArrayList<>();
            while (rs.next()) {
                Category category = new Category();
                category.setId(rs.getLong("id"));
                category.setName(rs.getString("name"));
                category.setSortOrder(rs.getInt("sort_order"));
                if (rs.getTimestamp("created_at") != null) {
                    category.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                }
                categories.add(category);
            }
            return categories;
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
}
