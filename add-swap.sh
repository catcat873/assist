#!/bin/bash

# 添加 Swap 内存脚本
# 用于解决云服务器内存不足问题

set -e

echo "=== 添加 Swap 内存 ==="

# 检查是否已有 swap
if swapon --show | grep -q '/swapfile'; then
    echo "⚠️  检测到已存在 swap，先禁用..."
    sudo swapoff /swapfile
    sudo rm -f /swapfile
fi

# 设置 swap 大小（默认 2GB，可根据需要调整）
SWAP_SIZE=${1:-2G}
echo "📦 创建 ${SWAP_SIZE} swap 文件..."

# 创建 swap 文件
sudo fallocate -l $SWAP_SIZE /swapfile || sudo dd if=/dev/zero of=/swapfile bs=1M count=2048

# 设置权限
sudo chmod 600 /swapfile

# 设置为 swap
sudo mkswap /swapfile

# 启用 swap
sudo swapon /swapfile

# 验证
echo ""
echo "✓ Swap 已启用："
swapon --show
echo ""
free -h

# 使 swap 永久生效
if ! grep -q '/swapfile' /etc/fstab; then
    echo ""
    echo "📝 添加到 /etc/fstab 使其永久生效..."
    echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
fi

# 优化 swap 使用策略
echo ""
echo "⚙️  优化 swap 参数..."
sudo sysctl vm.swappiness=10
sudo sysctl vm.vfs_cache_pressure=50

# 永久保存优化参数
if ! grep -q 'vm.swappiness' /etc/sysctl.conf; then
    echo 'vm.swappiness=10' | sudo tee -a /etc/sysctl.conf
    echo 'vm.vfs_cache_pressure=50' | sudo tee -a /etc/sysctl.conf
fi

echo ""
echo "✅ Swap 配置完成！"
echo ""
echo "💡 提示："
echo "   - 当前 swap 大小: ${SWAP_SIZE}"
echo "   - 如需修改大小，运行: bash add-swap.sh 4G"
echo "   - 现在可以重新运行安装命令"
