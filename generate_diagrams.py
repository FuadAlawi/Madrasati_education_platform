#!/usr/bin/env python3
"""
Diagram Generator for Madrasati Reliability Strategy
Generates architecture diagram, fault tree, and humanization checklist
"""

import matplotlib.pyplot as plt
import matplotlib.patches as patches
from matplotlib.patches import FancyBboxPatch, ConnectionPatch
import numpy as np

def create_architecture_diagram():
    """Generate the system architecture diagram"""
    fig, ax = plt.subplots(1, 1, figsize=(14, 10))
    ax.set_xlim(0, 14)
    ax.set_ylim(0, 10)
    ax.axis('off')
    
    # Define colors
    client_color = '#E3F2FD'
    app_color = '#F3E5F5'
    data_color = '#E8F5E8'
    infra_color = '#FFF3E0'
    
    # Client Layer
    client_box = FancyBboxPatch((0.5, 7), 3, 2.5, 
                               boxstyle="round,pad=0.1", 
                               facecolor=client_color, 
                               edgecolor='#1976D2', linewidth=2)
    ax.add_patch(client_box)
    ax.text(2, 8.7, 'Client Layer', fontsize=14, fontweight='bold', ha='center')
    ax.text(2, 8.3, '• Web Browser', fontsize=10, ha='center')
    ax.text(2, 8.0, '• Mobile App', fontsize=10, ha='center')
    ax.text(2, 7.7, '• Desktop App', fontsize=10, ha='center')
    ax.text(2, 7.4, '• 10,000+ Users', fontsize=10, ha='center', style='italic')
    
    # Application Layer
    app_box = FancyBboxPatch((5, 6), 4, 4, 
                            boxstyle="round,pad=0.1", 
                            facecolor=app_color, 
                            edgecolor='#7B1FA2', linewidth=2)
    ax.add_patch(app_box)
    ax.text(7, 9.5, 'Application Layer', fontsize=14, fontweight='bold', ha='center')
    ax.text(7, 9.1, '• API Gateway', fontsize=10, ha='center')
    ax.text(7, 8.8, '• Identity Service', fontsize=10, ha='center')
    ax.text(7, 8.5, '• Exam Service', fontsize=10, ha='center')
    ax.text(7, 8.2, '• Assignment Service', fontsize=10, ha='center')
    ax.text(7, 7.9, '• Notification Service', fontsize=10, ha='center')
    ax.text(7, 7.6, '• Circuit Breakers', fontsize=10, ha='center')
    ax.text(7, 7.3, '• Load Balancing', fontsize=10, ha='center')
    ax.text(7, 6.9, '• Auto Scaling', fontsize=10, ha='center')
    ax.text(7, 6.5, '• Microservices', fontsize=10, ha='center', style='italic')
    
    # Data Layer
    data_box = FancyBboxPatch((10.5, 7), 3, 2.5, 
                             boxstyle="round,pad=0.1", 
                             facecolor=data_color, 
                             edgecolor='#388E3C', linewidth=2)
    ax.add_patch(data_box)
    ax.text(12, 8.7, 'Data Layer', fontsize=14, fontweight='bold', ha='center')
    ax.text(12, 8.3, '• Primary Database', fontsize=10, ha='center')
    ax.text(12, 8.0, '• Read Replicas', fontsize=10, ha='center')
    ax.text(12, 7.7, '• File Storage', fontsize=10, ha='center')
    ax.text(12, 7.4, '• Cache Layer', fontsize=10, ha='center')
    
    # Infrastructure Layer
    infra_box = FancyBboxPatch((5, 1), 4, 4, 
                              boxstyle="round,pad=0.1", 
                              facecolor=infra_color, 
                              edgecolor='#F57C00', linewidth=2)
    ax.add_patch(infra_box)
    ax.text(7, 4.5, 'Infrastructure Layer', fontsize=14, fontweight='bold', ha='center')
    ax.text(7, 4.1, '• Cloud Platform', fontsize=10, ha='center')
    ax.text(7, 3.8, '• Container Orchestration', fontsize=10, ha='center')
    ax.text(7, 3.5, '• Monitoring & Logging', fontsize=10, ha='center')
    ax.text(7, 3.2, '• Backup Systems', fontsize=10, ha='center')
    ax.text(7, 2.9, '• Security Controls', fontsize=10, ha='center')
    ax.text(7, 2.6, '• Network Infrastructure', fontsize=10, ha='center')
    ax.text(7, 2.3, '• Disaster Recovery', fontsize=10, ha='center')
    ax.text(7, 1.9, '• Multi-Region Setup', fontsize=10, ha='center', style='italic')
    
    # Arrows
    # Client to App
    arrow1 = ConnectionPatch((3.5, 8.2), (5, 8.2), "data", "data",
                           arrowstyle="<->", shrinkA=5, shrinkB=5, 
                           mutation_scale=20, fc="black", lw=2)
    ax.add_patch(arrow1)
    
    # App to Data
    arrow2 = ConnectionPatch((9, 8.2), (10.5, 8.2), "data", "data",
                           arrowstyle="<->", shrinkA=5, shrinkB=5, 
                           mutation_scale=20, fc="black", lw=2)
    ax.add_patch(arrow2)
    
    # App to Infrastructure
    arrow3 = ConnectionPatch((7, 6), (7, 5), "data", "data",
                           arrowstyle="<->", shrinkA=5, shrinkB=5, 
                           mutation_scale=20, fc="black", lw=2)
    ax.add_patch(arrow3)
    
    # Title and labels
    ax.text(7, 9.8, 'Madrasati Education Platform - System Architecture', 
            fontsize=16, fontweight='bold', ha='center')
    
    # Reliability features callout
    reliability_box = FancyBboxPatch((0.5, 0.5), 6, 1.5, 
                                   boxstyle="round,pad=0.1", 
                                   facecolor='#FFEBEE', 
                                   edgecolor='#D32F2F', linewidth=2)
    ax.add_patch(reliability_box)
    ax.text(3.5, 1.7, 'Reliability Features', fontsize=12, fontweight='bold', ha='center')
    ax.text(3.5, 1.4, '• 99.9% Availability Target', fontsize=9, ha='center')
    ax.text(3.5, 1.1, '• Circuit Breakers & Retry Logic', fontsize=9, ha='center')
    ax.text(3.5, 0.8, '• Auto-scaling & Load Balancing', fontsize=9, ha='center')
    
    # Performance metrics callout
    perf_box = FancyBboxPatch((7.5, 0.5), 6, 1.5, 
                             boxstyle="round,pad=0.1", 
                             facecolor='#E8F5E8', 
                             edgecolor='#388E3C', linewidth=2)
    ax.add_patch(perf_box)
    ax.text(10.5, 1.7, 'Performance Targets', fontsize=12, fontweight='bold', ha='center')
    ax.text(10.5, 1.4, '• <2s Response Time (95th percentile)', fontsize=9, ha='center')
    ax.text(10.5, 1.1, '• >1,000 Requests/Second', fontsize=9, ha='center')
    ax.text(10.5, 0.8, '• <0.1% Error Rate', fontsize=9, ha='center')
    
    plt.tight_layout()
    plt.savefig('/Users/fuadxxx/Desktop/Madrasati_education _platform/madrasati-reliability/docs/architecture_diagram.png', 
                dpi=300, bbox_inches='tight')
    plt.close()
    print("✅ Architecture diagram saved to docs/architecture_diagram.png")

def create_fault_tree_diagram():
    """Generate the fault tree analysis diagram"""
    fig, ax = plt.subplots(1, 1, figsize=(16, 12))
    ax.set_xlim(0, 16)
    ax.set_ylim(0, 12)
    ax.axis('off')
    
    # Colors for different levels
    top_color = '#FFCDD2'
    primary_color = '#FFE0B2'
    secondary_color = '#F3E5F5'
    leaf_color = '#E8F5E8'
    
    # Top Event
    top_event = FancyBboxPatch((6, 10), 4, 1.5, 
                              boxstyle="round,pad=0.1", 
                              facecolor=top_color, 
                              edgecolor='#D32F2F', linewidth=3)
    ax.add_patch(top_event)
    ax.text(8, 10.75, 'Platform Unavailable', fontsize=14, fontweight='bold', ha='center')
    ax.text(8, 10.25, 'During Exam', fontsize=14, fontweight='bold', ha='center')
    
    # OR Gate
    or_gate = patches.Polygon([(7.5, 9.5), (8.5, 9.5), (8, 9)], closed=True, 
                             facecolor='white', edgecolor='black', linewidth=2)
    ax.add_patch(or_gate)
    ax.text(8, 9.25, 'OR', fontsize=10, fontweight='bold', ha='center')
    
    # Primary Causes
    causes = [
        {'name': 'Network\nFailures', 'x': 2, 'subcauses': [
            'Internet Connectivity', 'CDN Failures', 'DNS Issues', 'Load Balancer Down'
        ]},
        {'name': 'Application\nCrashes', 'x': 6, 'subcauses': [
            'Memory Leaks', 'Unhandled Exceptions', 'Resource Exhaustion', 'Dependency Failures'
        ]},
        {'name': 'Database\nFailures', 'x': 10, 'subcauses': [
            'Primary DB Crash', 'Connection Pool Full', 'Query Timeouts', 'Data Corruption'
        ]},
        {'name': 'Human\nErrors', 'x': 14, 'subcauses': [
            'Bad Deployments', 'Config Mistakes', 'Poor Monitoring', 'Slow Response'
        ]}
    ]
    
    # Draw primary causes
    for i, cause in enumerate(causes):
        # Primary cause box
        cause_box = FancyBboxPatch((cause['x']-1, 7.5), 2, 1, 
                                  boxstyle="round,pad=0.1", 
                                  facecolor=primary_color, 
                                  edgecolor='#F57C00', linewidth=2)
        ax.add_patch(cause_box)
        ax.text(cause['x'], 8, cause['name'], fontsize=11, fontweight='bold', ha='center')
        
        # Connection to top event
        line = ConnectionPatch((8, 9), (cause['x'], 8.5), "data", "data",
                              arrowstyle="-", shrinkA=5, shrinkB=5, 
                              mutation_scale=20, fc="black", lw=1.5)
        ax.add_patch(line)
        
        # OR gate for subcauses
        or_sub = patches.Polygon([(cause['x']-0.25, 7), (cause['x']+0.25, 7), 
                                 (cause['x'], 6.5)], closed=True, 
                                facecolor='white', edgecolor='black', linewidth=1)
        ax.add_patch(or_sub)
        ax.text(cause['x'], 6.75, 'OR', fontsize=8, ha='center')
        
        # Connection to OR gate
        line2 = ConnectionPatch((cause['x'], 7.5), (cause['x'], 7), "data", "data",
                               arrowstyle="-", shrinkA=5, shrinkB=5, 
                               mutation_scale=20, fc="black", lw=1)
        ax.add_patch(line2)
        
        # Subcauses
        for j, subcause in enumerate(cause['subcauses']):
            sub_x = cause['x'] - 1.5 + j * 1
            sub_y = 4.5 - (j % 2) * 1.5
            
            subcause_box = FancyBboxPatch((sub_x-0.4, sub_y-0.3), 0.8, 0.6, 
                                         boxstyle="round,pad=0.05", 
                                         facecolor=leaf_color, 
                                         edgecolor='#388E3C', linewidth=1)
            ax.add_patch(subcause_box)
            ax.text(sub_x, sub_y, subcause, fontsize=8, ha='center', va='center')
            
            # Connection to OR gate
            line3 = ConnectionPatch((cause['x'], 6.5), (sub_x, sub_y+0.3), "data", "data",
                                   arrowstyle="-", shrinkA=5, shrinkB=5, 
                                   mutation_scale=20, fc="black", lw=0.8)
            ax.add_patch(line3)
    
    # Title
    ax.text(8, 11.5, 'Madrasati Platform - Fault Tree Analysis', 
            fontsize=16, fontweight='bold', ha='center')
    
    # Legend
    legend_box = FancyBboxPatch((0.5, 0.5), 4, 2, 
                               boxstyle="round,pad=0.1", 
                               facecolor='#F5F5F5', 
                               edgecolor='black', linewidth=1)
    ax.add_patch(legend_box)
    ax.text(2.5, 2.2, 'Legend', fontsize=12, fontweight='bold', ha='center')
    
    # Legend items
    legend_items = [
        {'color': top_color, 'label': 'Top Event'},
        {'color': primary_color, 'label': 'Primary Causes'},
        {'color': leaf_color, 'label': 'Basic Events'}
    ]
    
    for i, item in enumerate(legend_items):
        legend_item = FancyBboxPatch((0.7, 1.7-i*0.3), 0.3, 0.2, 
                                    boxstyle="round,pad=0.02", 
                                    facecolor=item['color'], 
                                    edgecolor='black', linewidth=1)
        ax.add_patch(legend_item)
        ax.text(1.2, 1.8-i*0.3, item['label'], fontsize=10, ha='left', va='center')
    
    # Mitigation strategies box
    mitigation_box = FancyBboxPatch((11, 0.5), 4.5, 2, 
                                   boxstyle="round,pad=0.1", 
                                   facecolor='#E3F2FD', 
                                   edgecolor='#1976D2', linewidth=2)
    ax.add_patch(mitigation_box)
    ax.text(13.25, 2.2, 'Mitigation Strategies', fontsize=12, fontweight='bold', ha='center')
    ax.text(13.25, 1.9, '• Multi-region deployment', fontsize=9, ha='center')
    ax.text(13.25, 1.7, '• Circuit breakers & retries', fontsize=9, ha='center')
    ax.text(13.25, 1.5, '• Database replication', fontsize=9, ha='center')
    ax.text(13.25, 1.3, '• Automated monitoring', fontsize=9, ha='center')
    ax.text(13.25, 1.1, '• Incident response procedures', fontsize=9, ha='center')
    ax.text(13.25, 0.9, '• Regular DR drills', fontsize=9, ha='center')
    ax.text(13.25, 0.7, '• Change management', fontsize=9, ha='center')
    
    plt.tight_layout()
    plt.savefig('/Users/fuadxxx/Desktop/Madrasati_education _platform/madrasati-reliability/docs/fault_tree.png', 
                dpi=300, bbox_inches='tight')
    plt.close()
    print("✅ Fault tree diagram saved to docs/fault_tree.png")

def create_humanization_checklist():
    """Generate the humanization checklist visualization"""
    fig, ax = plt.subplots(1, 1, figsize=(14, 10))
    ax.set_xlim(0, 14)
    ax.set_ylim(0, 10)
    ax.axis('off')
    
    # Title
    ax.text(7, 9.5, 'Madrasati Platform - Humanization Framework', 
            fontsize=16, fontweight='bold', ha='center')
    
    # Define categories and their items
    categories = [
        {
            'title': 'Equity & Accessibility',
            'color': '#E8F5E8',
            'border': '#388E3C',
            'x': 1, 'y': 7,
            'items': [
                '✅ Low-bandwidth optimization',
                '✅ WCAG 2.1 AA compliance',
                '✅ Multi-device support',
                '✅ Offline capabilities',
                '✅ Screen reader support',
                '✅ Voice input options'
            ]
        },
        {
            'title': 'Cultural Sensitivity',
            'color': '#FFF3E0',
            'border': '#F57C00',
            'x': 7.5, 'y': 7,
            'items': [
                '✅ Islamic calendar integration',
                '✅ RTL text support',
                '✅ Prayer time awareness',
                '✅ Cultural color schemes',
                '✅ Gender-appropriate content',
                '✅ Local holiday recognition'
            ]
        },
        {
            'title': 'Transparency & Communication',
            'color': '#E3F2FD',
            'border': '#1976D2',
            'x': 1, 'y': 3.5,
            'items': [
                '✅ Real-time status page',
                '✅ Proactive notifications',
                '✅ Clear incident updates',
                '✅ Performance reports',
                '✅ Help documentation',
                '✅ Training programs'
            ]
        },
        {
            'title': 'Data Protection & Privacy',
            'color': '#F3E5F5',
            'border': '#7B1FA2',
            'x': 7.5, 'y': 3.5,
            'items': [
                '✅ AES-256 encryption',
                '✅ TLS 1.3 transport',
                '✅ Role-based access',
                '✅ Audit logging',
                '✅ Data minimization',
                '✅ Consent management'
            ]
        }
    ]
    
    # Draw categories
    for category in categories:
        # Category box
        cat_box = FancyBboxPatch((category['x']-0.5, category['y']-1.5), 5.5, 3, 
                                boxstyle="round,pad=0.1", 
                                facecolor=category['color'], 
                                edgecolor=category['border'], linewidth=2)
        ax.add_patch(cat_box)
        
        # Category title
        ax.text(category['x']+2.25, category['y']+1.2, category['title'], 
                fontsize=13, fontweight='bold', ha='center')
        
        # Category items
        for i, item in enumerate(category['items']):
            ax.text(category['x'], category['y']+0.7-i*0.25, item, 
                   fontsize=10, ha='left', va='center')
    
    # Human oversight section
    oversight_box = FancyBboxPatch((2, 0.2), 10, 1.3, 
                                  boxstyle="round,pad=0.1", 
                                  facecolor='#FFEBEE', 
                                  edgecolor='#D32F2F', linewidth=2)
    ax.add_patch(oversight_box)
    ax.text(7, 1.3, 'Human Oversight & Intervention', 
            fontsize=13, fontweight='bold', ha='center')
    ax.text(4, 0.9, '✅ Manual override capabilities', fontsize=10, ha='left')
    ax.text(4, 0.65, '✅ 24/7 technical support', fontsize=10, ha='left')
    ax.text(4, 0.4, '✅ Ethical review processes', fontsize=10, ha='left')
    
    ax.text(10, 0.9, '✅ Escalation procedures', fontsize=10, ha='left')
    ax.text(10, 0.65, '✅ Community support forums', fontsize=10, ha='left')
    ax.text(10, 0.4, '✅ Mental health resources', fontsize=10, ha='left')
    
    plt.tight_layout()
    plt.savefig('/Users/fuadxxx/Desktop/Madrasati_education _platform/madrasati-reliability/docs/humanization_checklist.png', 
                dpi=300, bbox_inches='tight')
    plt.close()
    print("✅ Humanization checklist saved to docs/humanization_checklist.png")

def main():
    """Generate all diagrams"""
    print("🎨 Generating diagrams for Madrasati Reliability Strategy...")
    
    try:
        create_architecture_diagram()
        create_fault_tree_diagram()
        create_humanization_checklist()
        
        print("\n✅ All diagrams generated successfully!")
        print("📁 Diagrams saved in docs/ directory:")
        print("   • architecture_diagram.png")
        print("   • fault_tree.png") 
        print("   • humanization_checklist.png")
        
    except Exception as e:
        print(f"❌ Error generating diagrams: {e}")

if __name__ == "__main__":
    main()
