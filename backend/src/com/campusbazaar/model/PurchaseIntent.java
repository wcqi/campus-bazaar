package com.campusbazaar.model;

import com.campusbazaar.common.Jsonable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 商品购买意向实体，对应数据库中的 purchase_intents 表，并附带关联展示字段。
 */
public class PurchaseIntent implements Jsonable {
    private long id;
    private long productId;
    private long buyerId;
    private BigDecimal offerPrice;
    private String message;
    private String buyerContact;
    private String status = "PENDING";
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // 以下为联表查询展示字段，方便前端直接展示商品与买卖双方信息
    private String productTitle;
    private BigDecimal productPrice;
    private String productStatus;
    private String campusLocation;
    private long sellerId;
    private String sellerNickname;
    private String sellerContact;
    private String buyerNickname;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getProductId() { return productId; }
    public void setProductId(long productId) { this.productId = productId; }
    public long getBuyerId() { return buyerId; }
    public void setBuyerId(long buyerId) { this.buyerId = buyerId; }
    public BigDecimal getOfferPrice() { return offerPrice; }
    public void setOfferPrice(BigDecimal offerPrice) { this.offerPrice = offerPrice; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getBuyerContact() { return buyerContact; }
    public void setBuyerContact(String buyerContact) { this.buyerContact = buyerContact; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getProductTitle() { return productTitle; }
    public void setProductTitle(String productTitle) { this.productTitle = productTitle; }
    public BigDecimal getProductPrice() { return productPrice; }
    public void setProductPrice(BigDecimal productPrice) { this.productPrice = productPrice; }
    public String getProductStatus() { return productStatus; }
    public void setProductStatus(String productStatus) { this.productStatus = productStatus; }
    public String getCampusLocation() { return campusLocation; }
    public void setCampusLocation(String campusLocation) { this.campusLocation = campusLocation; }
    public long getSellerId() { return sellerId; }
    public void setSellerId(long sellerId) { this.sellerId = sellerId; }
    public String getSellerNickname() { return sellerNickname; }
    public void setSellerNickname(String sellerNickname) { this.sellerNickname = sellerNickname; }
    public String getSellerContact() { return sellerContact; }
    public void setSellerContact(String sellerContact) { this.sellerContact = sellerContact; }
    public String getBuyerNickname() { return buyerNickname; }
    public void setBuyerNickname(String buyerNickname) { this.buyerNickname = buyerNickname; }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("productId", productId);
        map.put("productTitle", productTitle);
        map.put("productPrice", productPrice);
        map.put("productStatus", productStatus);
        map.put("campusLocation", campusLocation);
        map.put("sellerId", sellerId);
        map.put("sellerNickname", sellerNickname);
        map.put("sellerContact", sellerContact);
        map.put("buyerId", buyerId);
        map.put("buyerNickname", buyerNickname);
        map.put("offerPrice", offerPrice);
        map.put("message", message);
        map.put("buyerContact", buyerContact);
        map.put("status", status);
        map.put("createdAt", createdAt);
        map.put("updatedAt", updatedAt);
        return map;
    }
}
