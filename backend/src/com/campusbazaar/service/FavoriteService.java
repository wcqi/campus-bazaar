package com.campusbazaar.service;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.dao.FavoriteDao;
import com.campusbazaar.dao.ProductDao;
import com.campusbazaar.model.Product;
import com.campusbazaar.model.User;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 商品收藏业务逻辑层。 */
public class FavoriteService {
    private final FavoriteDao favoriteDao;
    private final ProductDao productDao;

    public FavoriteService() {
        this(new FavoriteDao(), new ProductDao());
    }

    public FavoriteService(FavoriteDao favoriteDao, ProductDao productDao) {
        this.favoriteDao = favoriteDao;
        this.productDao = productDao;
    }

    /** 查询当前用户是否已收藏指定商品。 */
    public Map<String, Object> checkFavorited(User currentUser, long productId) {
        try {
            if (productDao.findById(productId).isEmpty()) {
                throw new ApiException(404, "商品不存在，ID=" + productId);
            }
            boolean favorited = favoriteDao.exists(currentUser.getId(), productId);
            return buildStatusResult(productId, favorited);
        } catch (SQLException e) {
            throw new ApiException(500, "查询收藏状态失败: " + e.getMessage(), e);
        }
    }

    /** 收藏商品。 */
    public Map<String, Object> addFavorite(User currentUser, long productId) {
        try {
            if (productDao.findById(productId).isEmpty()) {
                throw new ApiException(404, "商品不存在，ID=" + productId);
            }
            favoriteDao.add(currentUser.getId(), productId);
            return buildStatusResult(productId, true);
        } catch (SQLException e) {
            throw new ApiException(500, "收藏商品失败: " + e.getMessage(), e);
        }
    }

    /** 取消收藏商品。 */
    public Map<String, Object> removeFavorite(User currentUser, long productId) {
        try {
            favoriteDao.remove(currentUser.getId(), productId);
            return buildStatusResult(productId, false);
        } catch (SQLException e) {
            throw new ApiException(500, "取消收藏失败: " + e.getMessage(), e);
        }
    }

    /** 获取当前用户收藏的商品列表。 */
    public List<Product> listMyFavorites(User currentUser) {
        try {
            return favoriteDao.findProductsByUserId(currentUser.getId());
        } catch (SQLException e) {
            throw new ApiException(500, "获取我的收藏失败: " + e.getMessage(), e);
        }
    }

    private static Map<String, Object> buildStatusResult(long productId, boolean favorited) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productId", productId);
        result.put("favorited", favorited);
        return result;
    }
}
