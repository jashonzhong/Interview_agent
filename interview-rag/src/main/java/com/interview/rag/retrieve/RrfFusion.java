package com.interview.rag.retrieve;


import java.util.*;

/**
 * RRF（Reciprocal Rank Fusion，倒数排名融合）。
 * score(d) = Σ 1 / (k + rank_i(d))，k 常取 60。
 * 只看排名不看原始分数，所以能把"余弦距离"和"ts_rank"这两种量纲完全不同的分数量在一起。
 */
public final class RrfFusion {

    public static final int DEFAULT_K = 60;

    private RrfFusion(){}

    public static Map<String,Double> score(List<List<String>> rankedIdLists,int k){
        Map<String,Double> scores  =new HashMap<>();
        for(List<String> ids : rankedIdLists){
            for(int i=0;i<ids.size();i++){
                scores.merge(ids.get(i),1.0/(k+i+1),Double::sum );
            }
        }
        return scores;
    }

    public static List<String> order(Map<String,Double> scores,int topK){
        List<Map.Entry<String,Double>> entries = new ArrayList<>(scores.entrySet());
        entries.sort(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()));
        return entries.stream()
                .limit(topK)
                .map(Map.Entry::getKey)
                .toList();

    }
}
