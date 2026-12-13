package com.campusbazaar.service;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.dao.CategoryDao;
import com.campusbazaar.model.Category;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Map;

/** 商品分类管理业务逻辑层（增删改由管理员操作）。 */
public class CategoryService {
    private final CategoryDao categoryDao;

    public CategoryService() {
        this(new CategoryDao());
    }

    public CategoryService(CategoryDao categoryDao) {
        this.categoryDao = categoryDao;
    }

    /** 查询全部分类。 */
    public List<Category> listAll() {
        try {
            return categoryDao.findAll();
        } catch (SQLException e) {
            throw new ApiException(500, "查询商品分类失败: " + e.getMessage(), e);
        }
    }

    /** 管理员新增分类。 */
    public Category createCategory(Map<String, Object> body) {
        String name = validateName(JsonUtil.getString(body, "name"));
        Integer sortOrder = JsonUtil.getInt(body, "sortOrder", "排序权重（sortOrder）");
        int orderValue = sortOrder == null ? 0 : sortOrder;

        try {
            if (categoryDao.existsByName(name, null)) {
                throw new ApiException(409, "分类名称已存在：" + name);
            }
            Category category = new Category();
            category.setName(name);
            category.setSortOrder(orderValue);
            long newId = categoryDao.create(category);
            return categoryDao.findById(newId)
                    .orElseThrow(() -> new ApiException(500, "创建分类成功但未能读取数据"));
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(409, "分类名称已存在：" + name, e);
        } catch (SQLException e) {
            throw new ApiException(500, "创建商品分类失败: " + e.getMessage(), e);
        }
    }

    /** 管理员编辑分类。 */
    public Category updateCategory(long id, Map<String, Object> body) {
        try {
            Category existing = categoryDao.findById(id)
                    .orElseThrow(() -> new ApiException(404, "商品分类不存在，ID=" + id));

            if (body.containsKey("name")) {
                String name = validateName(JsonUtil.getString(body, "name"));
                if (categoryDao.existsByName(name, id)) {
                    throw new ApiException(409, "分类名称已存在：" + name);
                }
                existing.setName(name);
            }
            if (body.containsKey("sortOrder")) {
                Integer sortOrder = JsonUtil.getInt(body, "sortOrder", "排序权重（sortOrder）");
                if (sortOrder == null) {
                    throw new ApiException(400, "排序权重不能为空");
                }
                existing.setSortOrder(sortOrder);
            }

            categoryDao.update(existing);
            return categoryDao.findById(id)
                    .orElseThrow(() -> new ApiException(404, "商品分类不存在，ID=" + id));
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(409, "分类名称已存在", e);
        } catch (SQLException e) {
            throw new ApiException(500, "更新商品分类失败: " + e.getMessage(), e);
        }
    }

    /** 管理员删除分类；若分类下已有商品则返回 409 提示。 */
    public void deleteCategory(long id) {
        try {
            if (categoryDao.findById(id).isEmpty()) {
                throw new ApiException(404, "商品分类不存在，ID=" + id);
            }
            categoryDao.deleteById(id);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(409, "该分类下仍有商品，不能直接删除", e);
        } catch (SQLException e) {
            throw new ApiException(500, "删除商品分类失败: " + e.getMessage(), e);
        }
    }

    private static String validateName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new ApiException(400, "分类名称不能为空");
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > 50) {
            throw new ApiException(400, "分类名称长度不能超过 50 个字符");
        }
        return trimmed;
    }
}
