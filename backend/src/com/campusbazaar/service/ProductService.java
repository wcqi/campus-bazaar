package com.campusbazaar.service;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.dao.CategoryDao;
import com.campusbazaar.dao.ProductDao;
import com.campusbazaar.model.Category;
import com.campusbazaar.model.Product;
import com.campusbazaar.model.User;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 商品与分类业务逻辑层。
 * 负责参数校验、状态合法性检查，并把底层 SQLException 转为清晰的中文 ApiException。
 */
public class ProductService {
    /** 系统允许的四种商品状态（对应需求文档与数据库约定）。 */
    private static final Set<String> ALLOWED_STATUSES =
            Set.of("ON_SALE", "RESERVED", "SOLD", "OFF_SHELF");
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final ProductDao productDao;
    private final CategoryDao categoryDao;

    public ProductService() {
        this(new ProductDao(), new CategoryDao());
    }

    public ProductService(ProductDao productDao, CategoryDao categoryDao) {
        this.productDao = productDao;
        this.categoryDao = categoryDao;
    }

    /** 查询全部商品分类。 */
    public List<Category> listCategories() {
        try {
            return categoryDao.findAll();
        } catch (SQLException e) {
            throw new ApiException(500, "查询商品分类失败: " + e.getMessage(), e);
        }
    }

    /** 按商品标题关键词、分类 ID、状态筛选商品列表。 */
    public List<Product> searchProducts(String title, Long categoryId, String status) {
        return searchProducts(title, categoryId, status, null);
    }

    /** 按商品标题关键词、分类 ID、状态与卖家 ID 筛选商品列表。 */
    public List<Product> searchProducts(String title, Long categoryId, String status, Long sellerId) {
        String normalizedStatus = null;
        if (status != null && !status.isBlank()) {
            normalizedStatus = normalizeAndValidateStatus(status);
        }
        try {
            return productDao.search(title, categoryId, normalizedStatus, sellerId);
        } catch (SQLException e) {
            throw new ApiException(500, "查询商品列表失败: " + e.getMessage(), e);
        }
    }

    /** 根据主键查询商品详情，不存在时抛出 404。 */
    public Product getProductById(long id) {
        try {
            return productDao.findById(id)
                    .orElseThrow(() -> new ApiException(404, "商品不存在，ID=" + id));
        } catch (SQLException e) {
            throw new ApiException(500, "查询商品详情失败: " + e.getMessage(), e);
        }
    }

    /** 校验请求参数并由当前登录用户发布新商品，忽略客户端传入的 sellerId 防止冒充他人。 */
    public Product createProduct(Map<String, Object> body, User currentUser) {
        if (currentUser == null) {
            throw new ApiException(401, "请先登录后再发布商品");
        }

        Long categoryId = JsonUtil.getLong(body, "categoryId", "分类ID（categoryId）");
        if (categoryId == null || categoryId <= 0) {
            throw new ApiException(400, "分类ID（categoryId）不能为空且必须大于 0");
        }

        String title = validateTitle(JsonUtil.getString(body, "title"));
        BigDecimal price = validatePrice(JsonUtil.getBigDecimal(body, "price", "商品价格（price）"));
        String description = trimToNull(JsonUtil.getString(body, "description"));
        String campusLocation = validateMaxLength(trimToNull(JsonUtil.getString(body, "campusLocation")), 100, "交易地点");
        String imageUrl = validateMaxLength(trimToNull(JsonUtil.getString(body, "imageUrl")), 255, "图片链接");

        String rawStatus = JsonUtil.getString(body, "status");
        String status = (rawStatus == null || rawStatus.isBlank())
                ? "ON_SALE"
                : normalizeAndValidateStatus(rawStatus);

        try {
            if (!categoryDao.existsById(categoryId)) {
                throw new ApiException(400, "商品分类不存在，categoryId=" + categoryId);
            }
            Product product = new Product();
            product.setSellerId(currentUser.getId());
            product.setCategoryId(categoryId);
            product.setTitle(title);
            product.setDescription(description);
            product.setPrice(price);
            product.setCampusLocation(campusLocation);
            product.setImageUrl(imageUrl);
            product.setStatus(status);

            long newId = productDao.create(product);
            return getProductById(newId);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(400, "关联的卖家或分类不存在，请确认分类有效", e);
        } catch (SQLException e) {
            throw new ApiException(500, "发布商品失败: " + e.getMessage(), e);
        }
    }

    /** 根据 ID 更新商品信息；仅商品发布者本人或管理员有权限修改。 */
    public Product updateProduct(long id, Map<String, Object> body, User currentUser) {
        Product existing = getProductById(id);
        ensureOwnerOrAdmin(existing, currentUser, "无权修改他人发布的商品");

        if (body.containsKey("categoryId")) {
            Long categoryId = JsonUtil.getLong(body, "categoryId", "分类ID（categoryId）");
            if (categoryId == null || categoryId <= 0) {
                throw new ApiException(400, "分类ID（categoryId）不能为空且必须大于 0");
            }
            try {
                if (!categoryDao.existsById(categoryId)) {
                    throw new ApiException(400, "商品分类不存在，categoryId=" + categoryId);
                }
            } catch (SQLException e) {
                throw new ApiException(500, "校验商品分类失败: " + e.getMessage(), e);
            }
            existing.setCategoryId(categoryId);
        }

        if (body.containsKey("title")) {
            existing.setTitle(validateTitle(JsonUtil.getString(body, "title")));
        }
        if (body.containsKey("description")) {
            existing.setDescription(trimToNull(JsonUtil.getString(body, "description")));
        }
        if (body.containsKey("price")) {
            existing.setPrice(validatePrice(JsonUtil.getBigDecimal(body, "price", "商品价格（price）")));
        }
        if (body.containsKey("campusLocation")) {
            existing.setCampusLocation(validateMaxLength(trimToNull(JsonUtil.getString(body, "campusLocation")), 100, "交易地点"));
        }
        if (body.containsKey("imageUrl")) {
            existing.setImageUrl(validateMaxLength(trimToNull(JsonUtil.getString(body, "imageUrl")), 255, "图片链接"));
        }
        if (body.containsKey("status")) {
            String rawStatus = JsonUtil.getString(body, "status");
            if (rawStatus == null || rawStatus.isBlank()) {
                throw new ApiException(400, "商品状态不能为空");
            }
            existing.setStatus(normalizeAndValidateStatus(rawStatus));
        }
        if (body.containsKey("offShelfReason")) {
            existing.setOffShelfReason(validateMaxLength(trimToNull(JsonUtil.getString(body, "offShelfReason")), 255, "下架原因"));
        }

        try {
            boolean updated = productDao.update(existing);
            if (!updated) {
                throw new ApiException(404, "商品不存在，ID=" + id);
            }
            return getProductById(id);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(400, "关联的分类不存在，请确认 categoryId 有效", e);
        } catch (SQLException e) {
            throw new ApiException(500, "更新商品失败: " + e.getMessage(), e);
        }
    }

    /** 根据 ID 删除商品；仅商品发布者本人或管理员有权限删除。 */
    public void deleteProduct(long id, User currentUser) {
        Product existing = getProductById(id);
        ensureOwnerOrAdmin(existing, currentUser, "无权删除他人发布的商品");
        try {
            boolean deleted = productDao.deleteById(id);
            if (!deleted) {
                throw new ApiException(404, "商品不存在，ID=" + id);
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(409, "该商品已有收藏或购买意向记录，不能直接删除，请改为下架状态（OFF_SHELF）", e);
        } catch (SQLException e) {
            throw new ApiException(500, "删除商品失败: " + e.getMessage(), e);
        }
    }

    /** 管理员下架违规商品（强制要求填写下架原因）。 */
    public Product adminOffShelfProduct(long id, String rawReason, User adminUser) {
        if (adminUser == null || !adminUser.isAdmin()) {
            throw new ApiException(403, "仅管理员可执行违规下架操作");
        }
        String reason = trimToNull(rawReason);
        if (reason == null) {
            throw new ApiException(400, "请填写违规下架原因");
        }
        if (reason.length() > 255) {
            throw new ApiException(400, "下架原因长度不能超过 255 个字符");
        }

        Product existing = getProductById(id);
        existing.setStatus("OFF_SHELF");
        existing.setOffShelfReason(reason);
        try {
            productDao.update(existing);
            return getProductById(id);
        } catch (SQLException e) {
            throw new ApiException(500, "管理员下架商品失败: " + e.getMessage(), e);
        }
    }

    /** 管理员恢复商品为在售状态并清空下架原因。 */
    public Product adminRestoreProduct(long id, User adminUser) {
        if (adminUser == null || !adminUser.isAdmin()) {
            throw new ApiException(403, "仅管理员可执行恢复上架操作");
        }
        Product existing = getProductById(id);
        existing.setStatus("ON_SALE");
        existing.setOffShelfReason(null);
        try {
            productDao.update(existing);
            return getProductById(id);
        } catch (SQLException e) {
            throw new ApiException(500, "管理员恢复商品失败: " + e.getMessage(), e);
        }
    }

    private static void ensureOwnerOrAdmin(Product product, User currentUser, String deniedMessage) {
        if (currentUser == null) {
            throw new ApiException(401, "请先登录后再操作");
        }
        if (product.getSellerId() != currentUser.getId() && !currentUser.isAdmin()) {
            throw new ApiException(403, deniedMessage);
        }
    }

    private static String validateTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new ApiException(400, "商品标题不能为空");
        }
        String trimmed = title.trim();
        if (trimmed.length() > 100) {
            throw new ApiException(400, "商品标题长度不能超过 100 个字符");
        }
        return trimmed;
    }

    private static BigDecimal validatePrice(BigDecimal price) {
        if (price == null) {
            throw new ApiException(400, "商品价格（price）不能为空");
        }
        if (price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(400, "商品价格必须大于 0");
        }
        if (price.compareTo(MAX_PRICE) > 0) {
            throw new ApiException(400, "商品价格超出允许范围");
        }
        return price;
    }

    private static String normalizeAndValidateStatus(String rawStatus) {
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new ApiException(400, "不支持的商品状态: " + rawStatus + "，允许值: ON_SALE, RESERVED, SOLD, OFF_SHELF");
        }
        return normalized;
    }

    private static String validateMaxLength(String value, int maxLength, String fieldLabel) {
        if (value != null && value.length() > maxLength) {
            throw new ApiException(400, fieldLabel + "长度不能超过 " + maxLength + " 个字符");
        }
        return value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
