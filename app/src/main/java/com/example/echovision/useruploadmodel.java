package com.example.echovision;

public class useruploadmodel {

    private String id;
    private String name;
    private String phoneno;
    private String personname;
    private String image;

    public useruploadmodel(String id, String name,
                           String phoneno,
                           String personname,
                           String image) {

        this.id = id;
        this.name = name;
        this.phoneno = phoneno;
        this.personname = personname;
        this.image = image;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhoneno() {
        return phoneno;
    }

    public String getPersonname() {
        return personname;
    }

    // 🔥 IMPORTANT
    public String getImage() {
        return image;
    }
}