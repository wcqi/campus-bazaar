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

/** 商品数据访问对象，负责通过 JDBC 执行 products 表的增删改查。 */
public class ProductDao {
    /** 查询商品时统一读取的列（包含联表查询卖家昵称和联系方式），避免不同查询映射出不完整的实体。 */
    private static final String SELECT_SQL = "SELECT p.id, p.seller_id, p.category_id, p.title, p.description, p.price, "
            + "p.campus_location, p.image_url, p.status, p.off_shelf_reason, p.created_at, p.updated_at, "
            + "u.nickname AS seller_nickname, u.contact AS seller_contact "
            + "FROM products p LEFT JOIN users u ON p.seller_id = u.id";

    /** 新增商品并返回数据库生成的主键。 */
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

    /** 按主键查找商品；记录不存在时返回空 Optional。 */
    public Optional<Product> findById(long id) throws SQLException {
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_SQL + " WHERE p.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    /** 查询全部商品，沿用 search 的默认排序规则。 */
    public List<Product> findAll() throws SQLException { return search(null, null, null, null); }

    /** 按标题包含关系和/或分类筛选商品；为空的筛选条件会被忽略。 */
    public List<Product> search(String title, Long categoryId) throws SQLException {
        return search(title, categoryId, null, null);
    }

    /** 按标题、分类和/或商品状态筛选商品；为空的筛选条件会被忽略。 */
    public List<Product> search(String title, Long categoryId, String status) throws SQLException {
        return search(title, categoryId, status, null);
    }

    /** 按标题、分类、商品状态和/或卖家 ID 筛选商品；为空的筛选条件会被忽略。 */
    public List<Product> search(String title, Long categoryId, String status, Long sellerId) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_SQL).append(" WHERE 1=1");
        // 仅为实际启用的筛选条件追加参数，参数顺序与 SQL 占位符保持一致。
        if (title != null && !title.isBlank()) sql.append(" AND p.title LIKE ?");
        if (categoryId != null) sql.append(" AND p.category_id = ?");
        if (status != null && !status.isBlank()) sql.append(" AND p.status = ?");
        if (sellerId != null) sql.append(" AND p.seller_id = ?");
        sql.append(" ORDER BY p.created_at DESC, p.id DESC");
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (title != null && !title.isBlank()) ps.setString(i++, "%" + title.trim() + "%");
            if (categoryId != null) ps.setLong(i++, categoryId);
            if (status != null && !status.isBlank()) ps.setString(i++, status.trim());
            if (sellerId != null) ps.setLong(i, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Product> products = new ArrayList<>();
                while (rs.next()) products.add(map(rs));
                return products;
            }
        }
    }

    /** 根据商品 ID 更新商品字段；返回值表示是否更新到一条记录。 */
    public boolean update(Product product) throws SQLException {
        String sql = "UPDATE products SET seller_id=?, category_id=?, title=?, description=?, price=?, campus_location=?, image_url=?, status=?, off_shelf_reason=? WHERE id=?";
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, product);
            ps.setString(9, product.getOffShelfReason());
            ps.setLong(10, product.getId());
            return ps.executeUpdate() == 1;
        }
    }

    /** 按主键删除商品；返回值表示是否删除到一条记录。 */
    public boolean deleteById(long id) throws SQLException {
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id=?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        }
    }

    /** 按 INSERT/UPDATE SQL 的占位符顺序绑定商品字段。 */
    private static void bind(PreparedStatement ps, Product p) throws SQLException {
        ps.setLong(1, p.getSellerId()); ps.setLong(2, p.getCategoryId()); ps.setString(3, p.getTitle());
        ps.setString(4, p.getDescription()); ps.setBigDecimal(5, p.getPrice()); ps.setString(6, p.getCampusLocation());
        ps.setString(7, p.getImageUrl()); ps.setString(8, p.getStatus() == null ? "ON_SALE" : p.getStatus());
    }

    /** 将当前结果行转换为商品实体。 */
    private static Product map(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.setId(rs.getLong("id")); p.setSellerId(rs.getLong("seller_id")); p.setCategoryId(rs.getLong("category_id"));
        p.setTitle(rs.getString("title")); p.setDescription(rs.getString("description")); p.setPrice(rs.getBigDecimal("price"));
        p.setCampusLocation(rs.getString("campus_location")); p.setImageUrl(rs.getString("image_url"));
        p.setStatus(rs.getString("status")); p.setOffShelfReason(rs.getString("off_shelf_reason"));
        p.setSellerNickname(rs.getString("seller_nickname")); p.setSellerContact(rs.getString("seller_contact"));
        if (rs.getTimestamp("created_at") != null) p.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        if (rs.getTimestamp("updated_at") != null) p.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        return p;
    }
}
