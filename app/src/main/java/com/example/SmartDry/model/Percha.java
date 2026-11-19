package com.example.SmartDry.model;

public class Percha {

    private String id;
    private String nombre;
    private String imagen;
    private boolean ocupada;

    // Constructor vacío obligatorio para Firestore
    public Percha() {
    }

    public Percha(String id, String nombre,
                  String imagen, boolean ocupada) {
        this.id = id;
        this.nombre = nombre;
        this.imagen = imagen;
        this.ocupada = ocupada;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getImagen() {
        return imagen;
    }

    public void setImagen(String imagen) {
        this.imagen = imagen;
    }

    public boolean isOcupada() {
        return ocupada;
    }

    public void setOcupada(boolean ocupada) {
        this.ocupada = ocupada;
    }
}