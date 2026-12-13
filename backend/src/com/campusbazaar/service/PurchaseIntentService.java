package com.campusbazaar.service;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.config.DatabaseConfig;
import com.campusbazaar.dao.ProductDao;
import com.campusbazaar.dao.PurchaseIntentDao;
import com.campusbazaar.model.Product;
import com.campusbazaar.model.PurchaseIntent;
import com.campusbazaar.model.User;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 商品购买意向业务逻辑层。
 * 负责发起意向校验，以及卖家同意/拒绝/完成成交、买家取消意向的状态流转与事务同步。
 */
public class PurchaseIntentService {
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final PurchaseIntentDao intentDao;
    private final ProductDao productDao;

    public PurchaseIntentService() {
        this(new PurchaseIntentDao(), new ProductDao());
    }

    public PurchaseIntentService(PurchaseIntentDao intentDao, ProductDao productDao) {
        this.intentDao = intentDao;
        this.productDao = productDao;
    }

    /** 买家对在售商品发起购买意向。 */
    public PurchaseIntent createIntent(User buyer, Map<String, Object> body) {
        Long productId = JsonUtil.getLong(body, "productId", "商品ID（productId）");
        if (productId == null || productId <= 0) {
            throw new ApiException(400, "商品ID（productId）不能为空且必须大于 0");
        }

        try {
            Product product = productDao.findById(productId)
                    .orElseThrow(() -> new ApiException(404, "商品不存在，ID=" + productId));

            if (product.getSellerId() == buyer.getId()) {
                throw new ApiException(400, "不能对自己发布的商品发起购买意向");
            }
            if (!"ON_SALE".equalsIgnoreCase(product.getStatus())) {
                throw new ApiException(409, "当前商品状态不是“在售”，暂无法发起购买意向");
            }
            if (intentDao.existsActiveIntent(productId, buyer.getId())) {
                throw new ApiException(409, "你已对该商品发起过进行中的购买意向，请等待卖家处理");
            }

            BigDecimal offerPrice = JsonUtil.getBigDecimal(body, "offerPrice", "意向出价（offerPrice）");
            if (offerPrice == null) {
                offerPrice = product.getPrice();
            }
            if (offerPrice.compareTo(BigDecimal.ZERO) <= 0 || offerPrice.compareTo(MAX_PRICE) > 0) {
                throw new ApiException(400, "意向出价必须大于 0 且在合理范围内");
            }

            String message = trimToNull(JsonUtil.getString(body, "message"));
            if (message != null && message.length() > 255) {
                throw new ApiException(400, "留言长度不能超过 255 个字符");
            }

            String buyerContact = trimToNull(JsonUtil.getString(body, "buyerContact"));
            if (buyerContact == null) {
                buyerContact = trimToNull(buyer.getContact());
            }
            if (buyerContact != null && buyerContact.length() > 100) {
                throw new ApiException(400, "联系方式长度不能超过 100 个字符");
            }

            PurchaseIntent intent = new PurchaseIntent();
            intent.setProductId(productId);
            intent.setBuyerId(buyer.getId());
            intent.setOfferPrice(offerPrice);
            intent.setMessage(message);
            intent.setBuyerContact(buyerContact);
            intent.setStatus("PENDING");

            long newId = intentDao.create(intent);
            return intentDao.findById(newId)
                    .orElseThrow(() -> new ApiException(500, "发起购买意向成功但未能读取记录"));
        } catch (SQLException e) {
            throw new ApiException(500, "发起购买意向失败: " + e.getMessage(), e);
        }
    }

    /** 查询当前用户作为买家发起的所有意向。 */
    public List<PurchaseIntent> listSentIntents(User currentUser) {
        try {
            return intentDao.findByBuyerId(currentUser.getId());
        } catch (SQLException e) {
            throw new ApiException(500, "查询我发起的意向失败: " + e.getMessage(), e);
        }
    }

    /** 查询当前用户作为卖家收到的所有意向。 */
    public List<PurchaseIntent> listReceivedIntents(User currentUser) {
        try {
            return intentDao.findBySellerId(currentUser.getId());
        } catch (SQLException e) {
            throw new ApiException(500, "查询我收到的意向失败: " + e.getMessage(), e);
        }
    }

    /** 查询某个商品收到的意向列表（仅卖家本人或管理员可查看）。 */
    public List<PurchaseIntent> listProductIntents(User currentUser, long productId) {
        try {
            Product product = productDao.findById(productId)
                    .orElseThrow(() -> new ApiException(404, "商品不存在，ID=" + productId));
            if (product.getSellerId() != currentUser.getId() && !currentUser.isAdmin()) {
                throw new ApiException(403, "仅商品发布者本人或管理员可查看该商品的全部购买意向");
            }
            return intentDao.findByProductId(productId);
        } catch (SQLException e) {
            throw new ApiException(500, "查询商品购买意向失败: " + e.getMessage(), e);
        }
    }

    /**
     * 更新购买意向状态：
     * - ACCEPTED：卖家同意待确认意向，并把商品同步改为 RESERVED（已预订）
     * - REJECTED：卖家拒绝待确认意向
     * - CANCELLED：买家取消自己的 PENDING/ACCEPTED 意向；若原为 ACCEPTED 则把已预订商品恢复为 ON_SALE
     * - COMPLETED：卖家确认已同意的意向交易完成，并把商品同步改为 SOLD（已售出）
     */
    public PurchaseIntent updateStatus(User currentUser, long intentId, String rawTargetStatus) {
        if (rawTargetStatus == null || rawTargetStatus.isBlank()) {
            throw new ApiException(400, "请指定目标意向状态（status）");
        }
        String targetStatus = rawTargetStatus.trim().toUpperCase(Locale.ROOT);

        try {
            PurchaseIntent intent = intentDao.findById(intentId)
                    .orElseThrow(() -> new ApiException(404, "购买意向不存在，ID=" + intentId));

            String newProductStatus = validateAndResolveProductStatus(currentUser, intent, targetStatus);

            try (Connection c = DatabaseConfig.getConnection()) {
                c.setAutoCommit(false);
                try {
                    intentDao.updateStatus(c, intentId, targetStatus);
                    if (newProductStatus != null) {
                        intentDao.updateProductStatus(c, intent.getProductId(), newProductStatus);
                    }
                    c.commit();
                } catch (Exception ex) {
                    c.rollback();
                    throw ex;
                }
            }

            return intentDao.findById(intentId)
                    .orElseThrow(() -> new ApiException(500, "更新成功但未能读取最新意向记录"));
        } catch (SQLException e) {
            throw new ApiException(500, "更新购买意向状态失败: " + e.getMessage(), e);
        }
    }

    private static String validateAndResolveProductStatus(User user, PurchaseIntent intent, String targetStatus) {
        String current = intent.getStatus();
        boolean isBuyer = intent.getBuyerId() == user.getId();
        boolean isSeller = intent.getSellerId() == user.getId();

        switch (targetStatus) {
            case "ACCEPTED":
                if (!isSeller) {
                    throw new ApiException(403, "仅商品卖家本人可以同意购买意向");
                }
                if (!"PENDING".equals(current)) {
                    throw new ApiException(409, "仅“待卖家确认”状态的意向可以被同意");
                }
                if (!"ON_SALE".equalsIgnoreCase(intent.getProductStatus())) {
                    throw new ApiException(409, "当前商品不是“在售”状态，无法同意预订");
                }
                return "RESERVED";

            case "REJECTED":
                if (!isSeller) {
                    throw new ApiException(403, "仅商品卖家本人可以拒绝购买意向");
                }
                if (!"PENDING".equals(current)) {
                    throw new ApiException(409, "仅“待卖家确认”状态的意向可以被拒绝");
                }
                return null;

            case "CANCELLED":
                if (!isBuyer) {
                    throw new ApiException(403, "仅发起该意向的买家本人可以取消");
                }
                if (!"PENDING".equals(current) && !"ACCEPTED".equals(current)) {
                    throw new ApiException(409, "当前状态不允许取消购买意向");
                }
                return ("ACCEPTED".equals(current) && "RESERVED".equalsIgnoreCase(intent.getProductStatus()))
                        ? "ON_SALE"
                        : null;

            case "COMPLETED":
                if (!isSeller) {
                    throw new ApiException(403, "仅商品卖家本人可以确认交易完成");
                }
                if (!"ACCEPTED".equals(current)) {
                    throw new ApiException(409, "请先同意该购买意向，再标记交易完成");
                }
                return "SOLD";

            default:
                throw new ApiException(400, "不支持的意向状态: " + targetStatus + "，允许值: ACCEPTED, REJECTED, CANCELLED, COMPLETED");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
