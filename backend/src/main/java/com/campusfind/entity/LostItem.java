package com.campusfind.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="lost_items", indexes={
    @Index(name="idx_lost_matching", columnList="status,category,lostAt"),
    @Index(name="idx_lost_owner", columnList="owner_id,status")
})
public class LostItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="owner_id") private User owner;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private ItemCategory category;
    @Column(nullable=false,length=60) private String subtype="UNKNOWN";
    @Column(nullable=false,length=60) private String brand="UNKNOWN";
    @Column(nullable=false,length=40) private String primaryColor="UNKNOWN";
    @Column(nullable=false,columnDefinition="TEXT") private String description;
    @Column(columnDefinition="TEXT") private String cleanSummary;
    @Column(length=500) private String imageUrl;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private LostItemStatus status=LostItemStatus.PROCESSING;
    @Column(nullable=false,length=150) private String lostLocation;
    @Column(nullable=false) private Instant lostAt;
    private Instant createdAt=Instant.now();
    private Instant updatedAt=Instant.now();
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public User getOwner(){return owner;} public void setOwner(User owner){this.owner=owner;}
    public ItemCategory getCategory(){return category;} public void setCategory(ItemCategory category){this.category=category;}
    public String getSubtype(){return subtype;} public void setSubtype(String subtype){this.subtype=subtype;}
    public String getBrand(){return brand;} public void setBrand(String brand){this.brand=brand;}
    public String getPrimaryColor(){return primaryColor;} public void setPrimaryColor(String primaryColor){this.primaryColor=primaryColor;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public String getCleanSummary(){return cleanSummary;} public void setCleanSummary(String cleanSummary){this.cleanSummary=cleanSummary;}
    public String getImageUrl(){return imageUrl;} public void setImageUrl(String imageUrl){this.imageUrl=imageUrl;}
    public LostItemStatus getStatus(){return status;} public void setStatus(LostItemStatus status){this.status=status;}
    public String getLostLocation(){return lostLocation;} public void setLostLocation(String lostLocation){this.lostLocation=lostLocation;}
    public Instant getLostAt(){return lostAt;} public void setLostAt(Instant lostAt){this.lostAt=lostAt;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
    @PreUpdate void touch(){updatedAt=Instant.now();}
}
