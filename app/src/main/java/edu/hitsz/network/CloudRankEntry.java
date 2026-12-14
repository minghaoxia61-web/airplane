package edu.hitsz.network;

public class CloudRankEntry {

    private final String name;
    private final int score;

    public CloudRankEntry(String name, int score) {
        this.name = name;
        this.score = score;
    }

    public String getName() {
        return name;
    }

    public int getScore() {
        return score;
    }
}