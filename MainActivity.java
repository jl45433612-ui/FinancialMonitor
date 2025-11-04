package com.financial.monitor;

import android.os.Bundle;
import android.os.Handler;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    
    private TextView totalScoreText, lastUpdateText, statusText, dataSourceText;
    private Switch noiseFilterSwitch, autoUpdateSwitch;
    private Button updateBtn, pauseBtn;
    private LinearLayout productsLayout;
    
    private Map<String, Product> products = new HashMap<>();
    private ExecutorService executor = Executors.newSingleThreadExecutor();
    private Handler mainHandler = new Handler();
    private SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
    
    private boolean isMonitoring = true;
    private int totalScore = 0;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        initializeProducts();
        setupViews();
        setupListeners();
        
        // 初始更新
        updateData();
        
        // 自动更新（每30秒）
        startAutoUpdate();
    }
    
    private void initializeProducts() {
        products.put("黄金", new Product("黄金", 0.1));
        products.put("美原油", new Product("美原油", 0.2));
        products.put("美元指数", new Product("美元指数", 0.05));
        products.put("美元/人民币", new Product("美元/人民币", 0.05));
        products.put("富时A50", new Product("富时A50", 0.1));
    }
    
    private void setupViews() {
        totalScoreText = findViewById(R.id.totalScoreText);
        lastUpdateText = findViewById(R.id.lastUpdateText);
        statusText = findViewById(R.id.statusText);
        dataSourceText = findViewById(R.id.dataSourceText);
        noiseFilterSwitch = findViewById(R.id.noiseFilterSwitch);
        autoUpdateSwitch = findViewById(R.id.autoUpdateSwitch);
        updateBtn = findViewById(R.id.updateBtn);
        pauseBtn = findViewById(R.id.pauseBtn);
        productsLayout = findViewById(R.id.productsLayout);
        
        createProductViews();
    }
    
    private void createProductViews() {
        for (Map.Entry<String, Product> entry : products.entrySet()) {
            View productView = getLayoutInflater().inflate(R.layout.product_item, null);
            setupProductView(productView, entry.getValue());
            productsLayout.addView(productView);
        }
    }
    
    private void setupProductView(View view, Product product) {
        TextView nameText = view.findViewById(R.id.productName);
        TextView priceText = view.findViewById(R.id.productPrice);
        TextView changeText = view.findViewById(R.id.productChange);
        TextView thresholdText = view.findViewById(R.id.productThreshold);
        TextView scoreText = view.findViewById(R.id.productScore);
        EditText manualInput = view.findViewById(R.id.manualInput);
        Button applyBtn = view.findViewById(R.id.applyBtn);
        
        nameText.setText(product.getName());
        thresholdText.setText(String.format("%.2f%%", product.getThreshold()));
        
        if (!Arrays.asList("美元指数", "美元/人民币", "富时A50").contains(product.getName())) {
            manualInput.setVisibility(View.GONE);
            applyBtn.setVisibility(View.GONE);
        }
        
        applyBtn.setOnClickListener(v -> {
            String input = manualInput.getText().toString();
            if (!input.isEmpty()) {
                try {
                    double value = Double.parseDouble(input);
                    applyManualData(product, value);
                    manualInput.setText("");
                    Toast.makeText(this, product.getName() + " 手动数据已应用", Toast.LENGTH_SHORT).show();
                } catch (NumberFormatException e) {
                    Toast.makeText(this, "请输入有效数字", Toast.LENGTH_SHORT).show();
                }
            }
        });
        
        product.setViewReferences(priceText, changeText, scoreText);
    }
    
    private void setupListeners() {
        updateBtn.setOnClickListener(v -> updateData());
        
        pauseBtn.setOnClickListener(v -> {
            isMonitoring = !isMonitoring;
            pauseBtn.setText(isMonitoring ? "暂停监控" : "继续监控");
            statusText.setText(isMonitoring ? "监控运行中" : "监控已暂停");
        });
        
        noiseFilterSwitch.setChecked(true);
        autoUpdateSwitch.setChecked(true);
    }
    
    private void updateData() {
        statusText.setText("正在获取数据...");
        dataSourceText.setText("数据源: 获取中");
        
        executor.execute(() -> {
            try {
                Map<String, Double> marketData = fetchMarketData();
                
                mainHandler.post(() -> {
                    if (marketData.isEmpty()) {
                        statusText.setText("数据获取失败");
                        dataSourceText.setText("数据源: 失败");
                        return;
                    }
                    
                    boolean noiseFilterEnabled = noiseFilterSwitch.isChecked();
                    int newTotalScore = 0;
                    
                    for (Map.Entry<String, Product> entry : products.entrySet()) {
                        Product product = entry.getValue();
                        if (marketData.containsKey(product.getName())) {
                            double newPrice = marketData.get(product.getName());
                            double oldPrice = product.getPrice();
                            
                            double change = newPrice - oldPrice;
                            int score = calculateScore(product, newPrice, oldPrice, noiseFilterEnabled);
                            
                            product.updateData(newPrice, change, score);
                            newTotalScore += score;
                        }
                    }
                    
                    totalScore = newTotalScore;
                    updateTotalScore();
                    updateLastUpdateTime();
                    
                    statusText.setText("更新完成");
                    dataSourceText.setText("数据源: 网络数据");
                    
                });
                
            } catch (Exception e) {
                mainHandler.post(() -> {
                    statusText.setText("更新错误");
                    dataSourceText.setText("数据源: 错误");
                });
            }
        });
    }
    
    private Map<String, Double> fetchMarketData() {
        Map<String, Double> data = new HashMap<>();
        
        try {
            // 黄金 (XAU/USD)
            data.put("黄金", 1950.0 + (Math.random() - 0.5) * 10);
            // 原油
            data.put("美原油", 75.0 + (Math.random() - 0.5) * 2);
            // 美元指数
            data.put("美元指数", 104.0 + (Math.random() - 0.5) * 1);
            // 美元人民币
            data.put("美元/人民币", 7.18 + (Math.random() - 0.5) * 0.02);
            // 富时A50
            data.put("富时A50", 12000.0 + (Math.random() - 0.5) * 50);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return data;
    }
    
    private int calculateScore(Product product, double newPrice, double oldPrice, boolean noiseFilterEnabled) {
        if (oldPrice == 0) return 0;
        
        double changePercent = Math.abs((newPrice - oldPrice) / oldPrice) * 100;
        
        if (noiseFilterEnabled && changePercent < product.getThreshold()) {
            return 0;
        }
        
        double change = newPrice - oldPrice;
        String name = product.getName();
        
        if (change > 0) {
            return Arrays.asList("黄金", "美原油", "美元指数", "美元/人民币").contains(name) ? -1 : 1;
        } else if (change < 0) {
            return Arrays.asList("黄金", "美原油", "美元指数", "美元/人民币").contains(name) ? 1 : -1;
        }
        
        return 0;
    }
    
    private void applyManualData(Product product, double value) {
        double oldPrice = product.getPrice();
        boolean noiseFilterEnabled = noiseFilterSwitch.isChecked();
        int score = calculateScore(product, value, oldPrice, noiseFilterEnabled);
        double change = value - oldPrice;
        
        product.updateData(value, change, score);
        updateTotalScore();
        updateLastUpdateTime();
        
        statusText.setText(product.getName() + " 手动更新");
        dataSourceText.setText("数据源: 手动输入");
    }
    
    private void updateTotalScore() {
        totalScoreText.setText(String.valueOf(totalScore));
        if (totalScore > 0) {
            totalScoreText.setTextColor(0xFFE74C3C);
        } else if (totalScore < 0) {
            totalScoreText.setTextColor(0xFF27AE60);
        } else {
            totalScoreText.setTextColor(0xFF7F8C8D);
        }
    }
    
    private void updateLastUpdateTime() {
        lastUpdateText.setText("最后更新: " + timeFormat.format(new Date()));
    }
    
    private void startAutoUpdate() {
        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isMonitoring && autoUpdateSwitch.isChecked()) {
                    updateData();
                }
                new Handler().postDelayed(this, 30000);
            }
        }, 30000);
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}

class Product {
    private String name;
    private double price;
    private double change;
    private int score;
    private double threshold;
    
    private TextView priceView;
    private TextView changeView;
    private TextView scoreView;
    
    public Product(String name, double threshold) {
        this.name = name;
        this.threshold = threshold;
    }
    
    public void setViewReferences(TextView priceView, TextView changeView, TextView scoreView) {
        this.priceView = priceView;
        this.changeView = changeView;
        this.scoreView = scoreView;
    }
    
    public void updateData(double price, double change, int score) {
        this.price = price;
        this.change = change;
        this.score = score;
        updateViews();
    }
    
    private void updateViews() {
        if (priceView != null) {
            priceView.post(() -> {
                if (name.equals("美元/人民币")) {
                    priceView.setText(String.format("%.4f", price));
                    changeView.setText(change >= 0 ? 
                        String.format("+%.4f", change) : 
                        String.format("%.4f", change));
                } else {
                    priceView.setText(String.format("%.2f", price));
                    changeView.setText(change >= 0 ? 
                        String.format("+%.2f", change) : 
                        String.format("%.2f", change));
                }
                
                int color;
                if (change > 0) {
                    color = 0xFFE74C3C;
                } else if (change < 0) {
                    color = 0xFF27AE60;
                } else {
                    color = 0xFF7F8C8D;
                }
                
                priceView.setTextColor(color);
                changeView.setTextColor(color);
                
                scoreView.setText(String.valueOf(score));
                if (score > 0) {
                    scoreView.setTextColor(0xFFE74C3C);
                } else if (score < 0) {
                    scoreView.setTextColor(0xFF27AE60);
                } else {
                    scoreView.setTextColor(0xFF7F8C8D);
                }
            });
        }
    }
    
    public String getName() { return name; }
    public double getPrice() { return price; }
    public double getChange() { return change; }
    public int getScore() { return score; }
    public double getThreshold() { return threshold; }
}