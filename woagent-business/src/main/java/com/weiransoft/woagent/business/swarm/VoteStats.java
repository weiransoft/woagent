package com.weiransoft.woagent.business.swarm;

/**
 * 投票统计类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class VoteStats {
    private double agreeWeight = 0;
    private double disagreeWeight = 0;
    private double abstainWeight = 0;
    private int totalVotes = 0;

    /**
     * 添加同意权重
     * @param weight 权重
     */
    public void addAgree(double weight) {
        agreeWeight += weight;
    }

    /**
     * 添加反对权重
     * @param weight 权重
     */
    public void addDisagree(double weight) {
        disagreeWeight += weight;
    }

    /**
     * 添加弃权权重
     * @param weight 权重
     */
    public void addAbstain(double weight) {
        abstainWeight += weight;
    }

    /**
     * 获取同意权重
     * @return 同意权重
     */
    public double getAgreeWeight() {
        return agreeWeight;
    }

    /**
     * 获取反对权重
     * @return 反对权重
     */
    public double getDisagreeWeight() {
        return disagreeWeight;
    }

    /**
     * 获取弃权权重
     * @return 弃权权重
     */
    public double getAbstainWeight() {
        return abstainWeight;
    }

    /**
     * 获取总投票数
     * @return 总投票数
     */
    public int getTotalVotes() {
        return totalVotes;
    }

    /**
     * 设置总投票数
     * @param totalVotes 总投票数
     */
    public void setTotalVotes(int totalVotes) {
        this.totalVotes = totalVotes;
    }
}
