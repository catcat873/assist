/**
 * 微信配置页面
 */
import { useState, useEffect } from 'react';
import { Card, Form, Input, Button, message, Switch, Space, Tag, List } from 'antd';
import { SaveOutlined, PlusOutlined, DeleteOutlined } from '@ant-design/icons';
import { wechatApi } from '@/api/wechat';

export const WechatPage = () => {
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [backupWechats, setBackupWechats] = useState<string[]>([]);
  const [newWechat, setNewWechat] = useState('');

  const fetchConfig = async () => {
    setLoading(true);
    try {
      const response = await wechatApi.get();
      form.setFieldsValue({
        primary_wechat: response.primary_wechat,
        auto_rotate: response.auto_rotate,
      });
      setBackupWechats(response.backup_wechats || []);
    } catch (error) {
      message.error('获取配置失败');
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields();
      setSaving(true);
      
      await wechatApi.update({
        ...values,
        backup_wechats: backupWechats,
      });
      
      message.success('保存成功');
      fetchConfig();
    } catch (error) {
      console.error('保存失败:', error);
    } finally {
      setSaving(false);
    }
  };

  const handleAddBackup = () => {
    if (!newWechat.trim()) {
      message.warning('请输入微信号');
      return;
    }
    
    if (backupWechats.includes(newWechat.trim())) {
      message.warning('该微信号已存在');
      return;
    }
    
    setBackupWechats([...backupWechats, newWechat.trim()]);
    setNewWechat('');
    message.success('添加成功');
  };

  const handleRemoveBackup = (wechat: string) => {
    setBackupWechats(backupWechats.filter((w) => w !== wechat));
    message.success('删除成功');
  };

  useEffect(() => {
    fetchConfig();
  }, []);

  return (
    <div style={{ maxWidth: 800 }}>
      <Card
        title="微信配置"
        loading={loading}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
        >
          <Form.Item
            name="primary_wechat"
            label="主微信号"
            rules={[
              { required: true, message: '请输入主微信号' },
              { min: 6, max: 50, message: '微信号长度为 6-50 个字符' },
              { pattern: /^[a-zA-Z0-9_-]+$/, message: '微信号只能包含字母、数字、下划线和连字符' },
            ]}
            extra="主要使用的微信号，用于引导用户添加"
          >
            <Input
              placeholder="请输入主微信号"
              maxLength={50}
            />
          </Form.Item>

          <Form.Item
            label="备用微信号"
            extra="可添加多个备用微信号，用于轮换使用"
          >
            <Space.Compact style={{ width: '100%' }}>
              <Input
                placeholder="请输入备用微信号"
                value={newWechat}
                onChange={(e) => setNewWechat(e.target.value)}
                onPressEnter={handleAddBackup}
                maxLength={50}
              />
              <Button
                type="primary"
                icon={<PlusOutlined />}
                onClick={handleAddBackup}
              >
                添加
              </Button>
            </Space.Compact>

            {backupWechats.length > 0 && (
              <List
                style={{ marginTop: 16 }}
                bordered
                dataSource={backupWechats}
                renderItem={(item) => (
                  <List.Item
                    actions={[
                      <Button
                        type="link"
                        danger
                        size="small"
                        icon={<DeleteOutlined />}
                        onClick={() => handleRemoveBackup(item)}
                      >
                        删除
                      </Button>,
                    ]}
                  >
                    <Tag color="blue">{item}</Tag>
                  </List.Item>
                )}
              />
            )}
          </Form.Item>

          <Form.Item
            name="auto_rotate"
            label="自动轮换"
            valuePropName="checked"
            extra="启用后将自动在主微信号和备用微信号之间轮换"
          >
            <Switch checkedChildren="启用" unCheckedChildren="禁用" />
          </Form.Item>

          <Form.Item style={{ marginTop: 24 }}>
            <Button
              type="primary"
              htmlType="submit"
              icon={<SaveOutlined />}
              loading={saving}
            >
              保存配置
            </Button>
          </Form.Item>
        </Form>
      </Card>

      <Card
        title="使用说明"
        style={{ marginTop: 16 }}
        size="small"
      >
        <ul style={{ margin: 0, paddingLeft: 20 }}>
          <li>主微信号是主要使用的微信号，会在话术中自动替换 {'{微信号}'} 变量</li>
          <li>备用微信号可用于分流或轮换，降低单个微信号的风险</li>
          <li>启用自动轮换后，系统会在多个微信号之间自动切换</li>
          <li>微信号格式：6-50位字母、数字、下划线或连字符</li>
        </ul>
      </Card>
    </div>
  );
};
