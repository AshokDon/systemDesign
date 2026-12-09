public class Path {

    private int dist;
    private double etaInHourse; // expected time to Arrive

    public Path(int dist, double etaInHourse) {
        this.dist = dist;
        this.etaInHourse = etaInHourse;
    }

    public int getDist() {
        return dist;
    }

    public double getEtaInHourse() {
        return etaInHourse;
    }

    public void setDist(int dist) {
        this.dist = dist;
    }

    public void setEtaInHourse(double etaInHourse) {
        this.etaInHourse = etaInHourse;
    }

    @Override
    public String toString() {
        return "Path{" +
                "dist=" + dist +
                ", etaInHourse=" + etaInHourse +
                '}';
    }
}
