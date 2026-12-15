package com.campusfind.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="custody_logs", indexes=@Index(name="idx_custody_item_time",columnList="found_item_id,changedAt"))
public class CustodyLog {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="found_item_id") private FoundItem foundItem;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private CustodyHolder fromHolder;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private CustodyHolder toHolder;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private CustodyAction actionType;
    @ManyToOne(optional=false) @JoinColumn(name="handled_by_user_id") private User handledBy;
    @Column(length=255) private String notes;
    @Column(nullable=false) private Instant changedAt=Instant.now();
    public Long getId(){return id;} public FoundItem getFoundItem(){return foundItem;} public void setFoundItem(FoundItem value){foundItem=value;}
    public CustodyHolder getFromHolder(){return fromHolder;} public void setFromHolder(CustodyHolder value){fromHolder=value;}
    public CustodyHolder getToHolder(){return toHolder;} public void setToHolder(CustodyHolder value){toHolder=value;}
    public CustodyAction getActionType(){return actionType;} public void setActionType(CustodyAction value){actionType=value;}
    public User getHandledBy(){return handledBy;} public void setHandledBy(User value){handledBy=value;}
    public String getNotes(){return notes;} public void setNotes(String value){notes=value;}
    public Instant getChangedAt(){return changedAt;} public void setChangedAt(Instant value){changedAt=value;}
}
