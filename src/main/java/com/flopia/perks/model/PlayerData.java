package com.flopia.perks.model;

/** Сохраняемые настройки одного игрока. Поля изменяются только из основного потока сервера. */
public final class PlayerData {

    public double scale = 1.0;
    /** true, если размер выдал администратор: он не ограничивается диапазоном привилегии. */
    public boolean adminScale;

    public boolean particlesEnabled;
    public String particleType;

    public boolean glowEnabled;
    public String glowColor;

    public boolean joinEnabled;
    public String joinMessage;

    public boolean killEnabled;
    public String killType;

    public String lastName;
}
