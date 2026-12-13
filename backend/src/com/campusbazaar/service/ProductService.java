package com.campusbazaar.service;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.dao.CategoryDao;
import com.campusbazaar.dao.ProductDao;
import com.campusbazaar.model.Category;
import com.campusbazaar.model.Product;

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
        String normalizedStatus = null;
        if (status != null && !status.isBlank()) {
            normalizedStatus = normalizeAndValidateStatus(status);
        }
        try {
            return productDao.search(title, categoryId, normalizedStatus);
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

    /** 校验请求参数并创建新商品，返回写入数据库后的完整商品信息。 */
    public Product createProduct(Map<String, Object> body) {
        Long sellerId = JsonUtil.getLong(body, "sellerId", "卖家ID（sellerId）");
        if (sellerId == null || sellerId <= 0) {
            throw new ApiException(400, "卖家ID（sellerId）不能为空且必须大于 0");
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
            product.setSellerId(sellerId);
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
            throw new ApiException(400, "关联的卖家或分类不存在，请确认 sellerId 和 categoryId 有效", e);
        } catch (SQLException e) {
            throw new ApiException(500, "发布商品失败: " + e.getMessage(), e);
        }
    }

    /** 根据 ID 更新商品信息；支持只传需要修改的字段（部分更新）。 */
    public Product updateProduct(long id, Map<String, Object> body) {
        Product existing = getProductById(id);

        if (body.containsKey("sellerId")) {
            Long sellerId = JsonUtil.getLong(body, "sellerId", "卖家ID（sellerId）");
            if (sellerId == null || sellerId <= 0) {
                throw new ApiException(400, "卖家ID（sellerId）不能为空且必须大于 0");
            }
            existing.setSellerId(sellerId);
        }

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
            throw new ApiException(400, "关联的卖家或分类不存在，请确认 sellerId 和 categoryId 有效", e);
        } catch (SQLException e) {
            throw new ApiException(500, "更新商品失败: " + e.getMessage(), e);
        }
    }

    /** 根据 ID 删除商品；若商品已有收藏或购买意向关联，则提示改为下架。 */
    public void deleteProduct(long id) {
        getProductById(id);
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
