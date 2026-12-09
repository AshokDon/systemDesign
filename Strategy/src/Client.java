import java.util.Scanner;

public class Client {
    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);
        String mode = sc.next();
        GoogleMap googleMap = new GoogleMap(mode);
        System.out.println(googleMap.calculatePath("new Delhi","Mumbai"));
    }
}
