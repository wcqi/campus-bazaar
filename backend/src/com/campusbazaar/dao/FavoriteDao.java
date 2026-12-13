package com.campusbazaar.dao;

import com.campusbazaar.config.DatabaseConfig;
import com.campusbazaar.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 商品收藏数据访问对象，负责读写 favorites 表。 */
public class FavoriteDao {
    /** 检查用户是否已收藏指定商品。 */
    public boolean exists(long userId, long productId) throws SQLException {
        String sql = "SELECT 1 FROM favorites WHERE user_id = ? AND product_id = ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 添加收藏记录（若已存在则忽略，保证接口幂等）。 */
    public void add(long userId, long productId) throws SQLException {
        String sql = "INSERT IGNORE INTO favorites (user_id, product_id) VALUES (?, ?)";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, productId);
            ps.executeUpdate();
        }
    }

    /** 取消收藏指定商品。 */
    public boolean remove(long userId, long productId) throws SQLException {
        String sql = "DELETE FROM favorites WHERE user_id = ? AND product_id = ?";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, productId);
            return ps.executeUpdate() > 0;
        }
    }

    /** 查询指定用户收藏的所有商品（按收藏时间倒序）。 */
    public List<Product> findProductsByUserId(long userId) throws SQLException {
        String sql = "SELECT p.id, p.seller_id, p.category_id, p.title, p.description, p.price, "
                + "p.campus_location, p.image_url, p.status, p.off_shelf_reason, p.created_at, p.updated_at, "
                + "u.nickname AS seller_nickname, u.contact AS seller_contact "
                + "FROM favorites f "
                + "INNER JOIN products p ON f.product_id = p.id "
                + "LEFT JOIN users u ON p.seller_id = u.id "
                + "WHERE f.user_id = ? "
                + "ORDER BY f.created_at DESC, f.id DESC";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Product> list = new ArrayList<>();
                while (rs.next()) {
                    Product p = new Product();
                    p.setId(rs.getLong("id"));
                    p.setSellerId(rs.getLong("seller_id"));
                    p.setCategoryId(rs.getLong("category_id"));
                    p.setTitle(rs.getString("title"));
                    p.setDescription(rs.getString("description"));
                    p.setPrice(rs.getBigDecimal("price"));
                    p.setCampusLocation(rs.getString("campus_location"));
                    p.setImageUrl(rs.getString("image_url"));
                    p.setStatus(rs.getString("status"));
                    p.setOffShelfReason(rs.getString("off_shelf_reason"));
                    p.setSellerNickname(rs.getString("seller_nickname"));
                    p.setSellerContact(rs.getString("seller_contact"));
                    if (rs.getTimestamp("created_at") != null) {
                        p.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    }
                    if (rs.getTimestamp("updated_at") != null) {
                        p.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
                    }
                    list.add(p);
                }
                return list;
            }
        }
    }
}
