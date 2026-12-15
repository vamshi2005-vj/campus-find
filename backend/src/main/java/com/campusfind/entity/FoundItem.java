package com.campusfind.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Entity
@Table(name = "found_items", indexes = {
    @Index(name = "idx_found_matching", columnList = "status,category,foundAt"),
    @Index(name = "idx_found_tags", columnList = "category,subtype,brand,primaryColor"),
    @Index(name = "idx_found_roll", columnList = "detectedRollNumber"),
    @Index(name = "idx_found_custody", columnList = "custodyHolder,status")
})
public class FoundItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, unique=true, length=20) private String itemCode;
    @ManyToOne(optional=false) @JoinColumn(name="finder_id") private User finder;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private ItemCategory category;
    @Column(nullable=false, length=60) private String subtype = "UNKNOWN";
    @Column(nullable=false, length=60) private String brand = "UNKNOWN";
    @Column(nullable=false, length=40) private String primaryColor = "UNKNOWN";
    @Column(columnDefinition="TEXT") private String publicSummary;
    @JsonIgnore
    @Column(columnDefinition="TEXT") private String privateDetails;
    @Column(length=40) private String detectedRollNumber;
    @Column(length=500) private String blurredImageUrl;
    @JsonIgnore
    @Column(nullable=false, length=500) private String originalImageUrl;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private CustodyHolder custodyHolder = CustodyHolder.FINDER;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private FoundItemStatus status = FoundItemStatus.PROCESSING;
    @Column(nullable=false, length=150) private String foundLocation;
    @Column(nullable=false) private Instant foundAt;
    private Instant dropOffDeadline;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getItemCode(){return itemCode;} public void setItemCode(String itemCode){this.itemCode=itemCode;}
    public User getFinder(){return finder;} public void setFinder(User finder){this.finder=finder;}
    public ItemCategory getCategory(){return category;} public void setCategory(ItemCategory category){this.category=category;}
    public String getSubtype(){return subtype;} public void setSubtype(String subtype){this.subtype=subtype;}
    public String getBrand(){return brand;} public void setBrand(String brand){this.brand=brand;}
    public String getPrimaryColor(){return primaryColor;} public void setPrimaryColor(String primaryColor){this.primaryColor=primaryColor;}
    public String getPublicSummary(){return publicSummary;} public void setPublicSummary(String publicSummary){this.publicSummary=publicSummary;}
    public String getPrivateDetails(){return privateDetails;} public void setPrivateDetails(String privateDetails){this.privateDetails=privateDetails;}
    public String getDetectedRollNumber(){return detectedRollNumber;} public void setDetectedRollNumber(String detectedRollNumber){this.detectedRollNumber=detectedRollNumber;}
    public String getBlurredImageUrl(){return blurredImageUrl;} public void setBlurredImageUrl(String blurredImageUrl){this.blurredImageUrl=blurredImageUrl;}
    public String getOriginalImageUrl(){return originalImageUrl;} public void setOriginalImageUrl(String originalImageUrl){this.originalImageUrl=originalImageUrl;}
    public CustodyHolder getCustodyHolder(){return custodyHolder;} public void setCustodyHolder(CustodyHolder custodyHolder){this.custodyHolder=custodyHolder;}
    public FoundItemStatus getStatus(){return status;} public void setStatus(FoundItemStatus status){this.status=status;}
    public String getFoundLocation(){return foundLocation;} public void setFoundLocation(String foundLocation){this.foundLocation=foundLocation;}
    public Instant getFoundAt(){return foundAt;} public void setFoundAt(Instant foundAt){this.foundAt=foundAt;}
    public Instant getDropOffDeadline(){return dropOffDeadline;} public void setDropOffDeadline(Instant dropOffDeadline){this.dropOffDeadline=dropOffDeadline;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
    @PreUpdate void touch(){updatedAt=Instant.now();}
}
