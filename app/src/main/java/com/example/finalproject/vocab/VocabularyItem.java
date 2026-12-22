package com.example.finalproject.vocab;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

public class VocabularyItem {
    @Exclude
    private String id;
    @Exclude
    private boolean learned;

    @PropertyName("POS")
    private String POS;
    private String audio;
    private String example;
    private String meaning;
    private String picture;
    private String pronunciation;
    private int topic;
    private String word;

    public VocabularyItem() {
    }

    public VocabularyItem(String POS, String audio, String example, String meaning, String picture, String pronunciation, int topic, String word) {
        this.POS = POS;
        this.audio = audio;
        this.example = example;
        this.meaning = meaning;
        this.picture = picture;
        this.pronunciation = pronunciation;
        this.topic = topic;
        this.word = word;
    }

    @Exclude
    public String getId() {
        return id;
    }

    @Exclude
    public void setId(String id) {
        this.id = id;
    }

    @Exclude
    public boolean isLearned() {
        return learned;
    }

    @Exclude
    public void setLearned(boolean learned) {
        this.learned = learned;
    }

    @PropertyName("POS")
    public String getPOS() {
        return POS;
    }

    @PropertyName("POS")
    public void setPOS(String POS) {
        this.POS = POS;
    }

    public String getAudio() {
        return audio;
    }

    public void setAudio(String audio) {
        this.audio = audio;
    }

    public String getExample() {
        return example;
    }

    public void setExample(String example) {
        this.example = example;
    }

    @PropertyName("meaning")
    public String getMeaning() {
        return meaning;
    }

    @PropertyName("meaning")
    public void setMeaning(String meaning) {
        this.meaning = meaning;
    }

    // Đề phòng trường Firestore bị thừa dấu cách: "meaning "
    @PropertyName("meaning ")
    public void setMeaningWithSpace(String meaning) {
        if (this.meaning == null || this.meaning.isEmpty()) {
            this.meaning = meaning;
        }
    }

    public String getPicture() {
        return picture;
    }

    public void setPicture(String picture) {
        this.picture = picture;
    }

    public String getPronunciation() {
        return pronunciation;
    }

    public void setPronunciation(String pronunciation) {
        this.pronunciation = pronunciation;
    }

    public int getTopic() {
        return topic;
    }

    public void setTopic(int topic) {
        this.topic = topic;
    }

    public String getWord() {
        return word;
    }

    public void setWord(String word) {
        this.word = word;
    }
}
