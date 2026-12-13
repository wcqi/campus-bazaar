package com.campusbazaar.dao;

import com.campusbazaar.config.DatabaseConfig;
import com.campusbazaar.model.PurchaseIntent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 商品购买意向数据访问对象，负责读写 purchase_intents 表。 */
public class PurchaseIntentDao {
    private static final String SELECT_SQL = "SELECT "
            + "pi.id, pi.product_id, pi.buyer_id, pi.offer_price, pi.message, pi.buyer_contact, "
            + "pi.status, pi.created_at, pi.updated_at, "
            + "p.title AS product_title, p.price AS product_price, p.status AS product_status, "
            + "p.campus_location, p.seller_id, "
            + "seller.nickname AS seller_nickname, seller.contact AS seller_contact, "
            + "buyer.nickname AS buyer_nickname "
            + "FROM purchase_intents pi "
            + "INNER JOIN products p ON pi.product_id = p.id "
            + "LEFT JOIN users seller ON p.seller_id = seller.id "
            + "LEFT JOIN users buyer ON pi.buyer_id = buyer.id";

    /** 新增一条购买意向并返回生成的主键 ID。 */
    public long create(PurchaseIntent intent) throws SQLException {
        String sql = "INSERT INTO purchase_intents (product_id, buyer_id, offer_price, message, buyer_contact, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, intent.getProductId());
            ps.setLong(2, intent.getBuyerId());
            ps.setBigDecimal(3, intent.getOfferPrice());
            ps.setString(4, intent.getMessage());
            ps.setString(5, intent.getBuyerContact());
            ps.setString(6, intent.getStatus() == null ? "PENDING" : intent.getStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("创建购买意向成功但未能获取意向ID");
            }
        }
    }

    /** 按主键查询购买意向详情。 */
    public Optional<PurchaseIntent> findById(long id) throws SQLException {
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_SQL + " WHERE pi.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /** 查询指定买家发起的所有购买意向。 */
    public List<PurchaseIntent> findByBuyerId(long buyerId) throws SQLException {
        return queryList(SELECT_SQL + " WHERE pi.buyer_id = ? ORDER BY pi.created_at DESC, pi.id DESC", buyerId);
    }

    /** 查询指定卖家收到的所有购买意向。 */
    public List<PurchaseIntent> findBySellerId(long sellerId) throws SQLException {
        return queryList(SELECT_SQL + " WHERE p.seller_id = ? ORDER BY pi.created_at DESC, pi.id DESC", sellerId);
    }

    /** 查询某个商品收到的购买意向列表。 */
    public List<PurchaseIntent> findByProductId(long productId) throws SQLException {
        return queryList(SELECT_SQL + " WHERE pi.product_id = ? ORDER BY pi.created_at DESC, pi.id DESC", productId);
    }

    /** 判断某买家对某商品是否已有进行中（PENDING 或 ACCEPTED）的购买意向。 */
    public boolean existsActiveIntent(long productId, long buyerId) throws SQLException {
        String sql = "SELECT 1 FROM purchase_intents WHERE product_id = ? AND buyer_id = ? AND status IN ('PENDING', 'ACCEPTED')";
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, productId);
            ps.setLong(2, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 在同一数据库连接中更新意向状态（便于与商品状态修改放到同一事务内）。 */
    public boolean updateStatus(Connection c, long id, String newStatus) throws SQLException {
        String sql = "UPDATE purchase_intents SET status = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newStatus);
            ps.setLong(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    /** 在同一数据库连接中同步更新商品状态。 */
    public boolean updateProductStatus(Connection c, long productId, String newProductStatus) throws SQLException {
        String sql = "UPDATE products SET status = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newProductStatus);
            ps.setLong(2, productId);
            return ps.executeUpdate() == 1;
        }
    }

    private List<PurchaseIntent> queryList(String sql, long param) throws SQLException {
        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                List<PurchaseIntent> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(map(rs));
                }
                return list;
            }
        }
    }

    private static PurchaseIntent map(ResultSet rs) throws SQLException {
        PurchaseIntent item = new PurchaseIntent();
        item.setId(rs.getLong("id"));
        item.setProductId(rs.getLong("product_id"));
        item.setBuyerId(rs.getLong("buyer_id"));
        item.setOfferPrice(rs.getBigDecimal("offer_price"));
        item.setMessage(rs.getString("message"));
        item.setBuyerContact(rs.getString("buyer_contact"));
        item.setStatus(rs.getString("status"));
        item.setProductTitle(rs.getString("product_title"));
        item.setProductPrice(rs.getBigDecimal("product_price"));
        item.setProductStatus(rs.getString("product_status"));
        item.setCampusLocation(rs.getString("campus_location"));
        item.setSellerId(rs.getLong("seller_id"));
        item.setSellerNickname(rs.getString("seller_nickname"));
        item.setSellerContact(rs.getString("seller_contact"));
        item.setBuyerNickname(rs.getString("buyer_nickname"));
        if (rs.getTimestamp("created_at") != null) {
            item.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        }
        if (rs.getTimestamp("updated_at") != null) {
            item.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        }
        return item;
    }
}
